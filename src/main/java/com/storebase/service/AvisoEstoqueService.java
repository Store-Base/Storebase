package com.storebase.service;

import com.storebase.model.AvisoEstoque;
import com.storebase.model.Loja;
import com.storebase.model.Produto;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.model.SituacaoEstoque;
import com.storebase.repository.AvisoEstoqueRepository;
import com.storebase.util.Contexto;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailAuthenticationException;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Um e-mail por dia, por empresa, com os produtos em estoque critico de cada loja. So sai com o servidor ligado; se ele estava desligado na
 * hora marcada, sai quando ligar, no mesmo dia. Sem produto critico, nao envia nada.
 */
@Service
public class AvisoEstoqueService {

    private static final Logger log = LoggerFactory.getLogger(AvisoEstoqueService.class);
    private static final Pattern EMAIL = Pattern.compile("[^\\s@,;<>]+@[^\\s@,;<>]+\\.[^\\s@,;<>]+");
    private static final int MAXIMO_DESTINATARIOS = 5;
    private static final int TAMANHO_DESTINATARIOS = 500;

    @Autowired
    private AvisoEstoqueRepository avisoRepository;

    @Autowired
    private ProdutoService produtoService;

    @Autowired
    private AuditoriaService auditoria;

    @Autowired
    private EmpresaService empresaService;

    @Autowired
    private LojaService lojaService;

    @Autowired
    private ObjectProvider<JavaMailSender> carteiro;

    @Value("${spring.mail.host:}")
    private String servidor;

    @Value("${storebase.email.remetente:}")
    private String remetente;

    public AvisoEstoque.Situacao buscar() {
        return new AvisoEstoque.Situacao(avisoRepository.buscar().orElse(AvisoEstoque.PADRAO), servidorConfigurado());
    }

    @Transactional
    public void salvar(AvisoEstoque.Entrada entrada) {
        List<String> enderecos = separar(entrada.destinatarios());
        if (entrada.ligado() && enderecos.isEmpty()) {
            throw new IllegalArgumentException("Informe o e-mail que vai receber o aviso.");
        }
        for (String endereco : enderecos) {
            if (!EMAIL.matcher(endereco).matches()) {
                throw new IllegalArgumentException("E-mail inválido: " + endereco);
            }
        }
        String destinatarios = String.join(", ", enderecos);
        if (enderecos.size() > MAXIMO_DESTINATARIOS || destinatarios.length() > TAMANHO_DESTINATARIOS) {
            throw new IllegalArgumentException("Informe no máximo " + MAXIMO_DESTINATARIOS + " e-mails.");
        }
        if (entrada.hora() == null || entrada.hora() < 0 || entrada.hora() > 23) {
            throw new IllegalArgumentException("Hora do envio inválida.");
        }
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.CONFIGURACAO_AVISO, 1);
        avisoRepository.salvar(entrada.ligado(), destinatarios, entrada.hora());
        auditoria.registrar(antes);
    }

    /** Vai na hora para os enderecos salvos e nao conta como o aviso do dia. */
    public void enviarTeste() {
        if (!servidorConfigurado()) {
            throw new IllegalArgumentException("O servidor de e-mail ainda não foi configurado.");
        }
        List<String> enderecos = separar(avisoRepository.buscar().orElse(AvisoEstoque.PADRAO).destinatarios());
        if (enderecos.isEmpty()) {
            throw new IllegalArgumentException("Salve antes o e-mail que vai receber o aviso.");
        }
        List<Criticos> criticos = listarCriticos();
        try {
            enviar(enderecos, "Teste do aviso de estoque", "Este é um teste. O aviso diário vai chegar assim:\n\n"
                    + (criticos.isEmpty() ? "Nenhum produto está com estoque crítico agora." : montarTexto(criticos)));
        } catch (MailException e) {
            log.warn("Falha no teste do aviso de estoque: {}", e.getMessage());
            throw new IllegalArgumentException(explicar(e));
        }
    }

    @Scheduled(initialDelayString = "PT1M", fixedDelayString = "PT10M")
    public void verificar() {
        if (!servidorConfigurado()) {
            return;
        }
        // Cada empresa tem os seus enderecos, o seu horario e os seus produtos.
        for (Contexto.Local local : empresaService.locaisAtivos()) {
            Contexto.usar(local);
            try {
                verificar(LocalDateTime.now());
            } catch (RuntimeException e) {
                log.warn("Falha ao conferir o estoque da empresa {}: {}", local.empresaId(), e.getMessage());
            } finally {
                Contexto.limpar();
            }
        }
    }

    void verificar(LocalDateTime agora) {
        AvisoEstoque aviso = avisoRepository.buscar().orElse(AvisoEstoque.PADRAO);
        if (!aviso.ligado() || agora.getHour() < aviso.hora() || agora.toLocalDate().equals(aviso.ultimoEnvio())) {
            return;
        }
        List<Criticos> criticos = listarCriticos();
        if (criticos.isEmpty()) {
            return;
        }
        int total = criticos.stream().mapToInt(loja -> loja.produtos().size()).sum();
        try {
            enviar(separar(aviso.destinatarios()), total == 1
                    ? "1 produto com estoque crítico" : total + " produtos com estoque crítico",
                    montarTexto(criticos));
        } catch (MailException e) {
            log.warn("Falha no aviso de estoque, nova tentativa em 10 minutos: {}", e.getMessage());
            avisoRepository.registrarErro(explicar(e));
            return;
        }
        avisoRepository.registrarEnvio(agora.toLocalDate());
    }

    private boolean servidorConfigurado() {
        return !servidor.isBlank() && carteiro.getIfAvailable() != null;
    }

    /** @param loja nulo quando a empresa so tem uma: o e-mail nao precisa dizer qual */
    private record Criticos(String loja, List<Produto> produtos) {
    }

    private List<Criticos> listarCriticos() {
        List<Loja> lojas = lojaService.ativas();
        if (lojas.size() <= 1) {
            List<Produto> produtos = criticosDaLojaAtual();
            return produtos.isEmpty() ? List.of() : List.of(new Criticos(null, produtos));
        }
        Contexto.Local antes = Contexto.atual();
        try {
            return lojas.stream().map(loja -> {
                Contexto.usar(antes.naLoja(loja.id()));
                return new Criticos(loja.nome(), criticosDaLojaAtual());
            }).filter(criticos -> !criticos.produtos().isEmpty()).toList();
        } finally {
            Contexto.usar(antes);
        }
    }

    private List<Produto> criticosDaLojaAtual() {
        return produtoService.listarEstoqueBaixo(null).stream()
                .filter(produto -> produto.getSituacaoEstoque() == SituacaoEstoque.CRITICO)
                .toList();
    }

    private void enviar(List<String> enderecos, String assunto, String texto) {
        SimpleMailMessage mensagem = new SimpleMailMessage();
        mensagem.setFrom(remetente);
        mensagem.setTo(enderecos.toArray(String[]::new));
        mensagem.setSubject("StoreBase: " + assunto);
        mensagem.setText(texto);
        carteiro.getObject().send(mensagem);
    }

    private static String montarTexto(List<Criticos> criticos) {
        return criticos.stream()
                .map(grupo -> (grupo.loja() == null ? "" : grupo.loja() + ":\n") + grupo.produtos().stream()
                        .map(produto -> "- " + produto.getNome() + " (" + produto.getCodigo() + "): "
                                + produto.getQuantidadeEstoque() + " em estoque, mínimo de " + produto.getEstoqueMinimo())
                        .collect(Collectors.joining("\n")))
                .collect(Collectors.joining("\n\n", "Produtos com menos da metade do estoque mínimo:\n\n",
                        "\n\nPara mudar ou desligar este aviso, abra Configurações no StoreBase.\n"));
    }

    /** O detalhe tecnico fica so no console do servidor. */
    private static String explicar(MailException e) {
        return e instanceof MailAuthenticationException
                ? "O servidor de e-mail recusou o usuário ou a senha."
                : "Não foi possível enviar pelo servidor de e-mail. Confira o endereço, a porta e a internet.";
    }

    private static List<String> separar(String destinatarios) {
        return destinatarios == null ? List.of() : Arrays.stream(destinatarios.split("[,;]"))
                .map(String::trim).filter(endereco -> !endereco.isEmpty()).distinct().toList();
    }
}
