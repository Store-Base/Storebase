package com.storebase.service;

import com.storebase.util.Quantidade;
import com.storebase.integracao.ClienteHttp;
import com.storebase.model.Backup;
import com.storebase.model.Empresa;
import com.storebase.model.Produto;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.model.SituacaoEstoque;
import com.storebase.repository.ExportacaoRepository;
import com.storebase.repository.TelegramRepository;
import com.storebase.util.Contexto;
import com.storebase.util.Dinheiro;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.regex.Pattern;

/**
 * Resumo do dia e falha do backup no celular, por um bot do Telegram que a loja cria. Nomes de clientes e de
 * fornecedores so vao se pedido. So sai com o servidor ligado; desligado na hora marcada, sai ao ligar, no mesmo dia.
 */
@Service
public class TelegramService {

    private static final Logger log = LoggerFactory.getLogger(TelegramService.class);
    /** O formato que o BotFather entrega. Conferido antes de entrar no endereco chamado. */
    private static final Pattern TOKEN = Pattern.compile("\\d{5,}:[A-Za-z0-9_-]{30,}");
    private static final Pattern CHAT = Pattern.compile("-?\\d{4,20}");
    private static final String CONTEXTO_CIFRA = "telegram";
    /** O limite de uma mensagem no Telegram e 4096 caracteres. */
    private static final int TAMANHO_MENSAGEM = 4000;

    @Value("${storebase.telegram.url:https://api.telegram.org}")
    private String endereco;

    @Autowired
    private ClienteHttp http;
    @Autowired
    private ChaveChat chave;
    @Autowired
    private TelegramRepository repository;
    @Autowired
    private ExportacaoRepository consultas;
    @Autowired
    private EmpresaService empresas;
    @Autowired
    private ProdutoService produtos;
    @Autowired
    private BackupService backup;
    @Autowired
    private AuditoriaService auditoria;

    /** O token nunca volta do servidor: so se ja ha um. */
    public record Situacao(boolean ligado, boolean temToken, String chatId, int hora, boolean vendas,
                           boolean contas, boolean estoque, boolean backup, boolean nomes, LocalDate ultimoEnvio,
                           String ultimoErro) {
    }

    /** @param token vazio mantem o que esta gravado */
    public record Entrada(boolean ligado, String token, String chatId, int hora, boolean vendas, boolean contas,
                          boolean estoque, boolean backup, boolean nomes) {
    }

    public record Conversa(String id, String nome) {
    }

    public Situacao situacao() {
        return repository.buscar().map(g -> new Situacao(g.ligado(), g.token() != null, g.chatId(), g.hora(),
                g.vendas(), g.contas(), g.estoque(), g.backup(), g.nomes(), g.ultimoEnvio(), g.ultimoErro()))
                .orElse(new Situacao(false, false, null, 18, true, true, true, true, false, null, null));
    }

    @Transactional
    public void salvar(Entrada e) {
        if (e.hora() < 0 || e.hora() > 23) {
            throw new IllegalArgumentException("Hora do envio inválida.");
        }
        byte[] token = e.token() == null || e.token().isBlank()
                ? repository.buscar().map(TelegramRepository.Gravada::token).orElse(null)
                : chave.cifrar(conferirToken(e.token()), CONTEXTO_CIFRA);
        String chat = e.chatId() == null || e.chatId().isBlank() ? null : e.chatId().strip();
        if (chat != null && !CHAT.matcher(chat).matches()) {
            throw new IllegalArgumentException("O número da conversa só tem algarismos. Use \"Encontrar minha conversa\".");
        }
        if (e.ligado() && (token == null || chat == null)) {
            throw new IllegalArgumentException("Para ligar, informe o token do bot e a conversa que vai receber.");
        }
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.CONFIGURACAO_TELEGRAM, 1);
        repository.salvar(new TelegramRepository.Gravada(e.ligado(), token, chat, e.hora(), e.vendas(), e.contas(),
                e.estoque(), e.backup(), e.nomes(), null, null, null));
        auditoria.registrar(antes);
    }

    /** Quem ja mandou mensagem para o bot. */
    public List<Conversa> conversas(String tokenDigitado) {
        String token = tokenDigitado == null || tokenDigitado.isBlank()
                ? token(exigirGravada()) : conferirToken(tokenDigitado);
        Map<String, String> achadas = new LinkedHashMap<>();
        for (JsonNode atualizacao : chamar(token, "getUpdates", null).path("result")) {
            JsonNode chat = atualizacao.path("message").path("chat");
            if (chat.path("id").isMissingNode()) {
                continue;
            }
            String nome = chat.path("title").asString("");
            if (nome.isEmpty()) {
                nome = (chat.path("first_name").asString("") + " " + chat.path("last_name").asString("")).strip();
            }
            achadas.put(chat.path("id").asString(), nome);
        }
        return achadas.entrySet().stream().map(a -> new Conversa(a.getKey(), a.getValue())).toList();
    }

    public String previa() {
        TelegramRepository.Gravada g = repository.buscar()
                .orElse(new TelegramRepository.Gravada(false, null, null, 18, true, true, true, true, false, null,
                        null, null));
        return montar(g, LocalDate.now());
    }

    /** Manda agora o resumo de hoje; nao conta como o envio do dia. */
    public void testar() {
        TelegramRepository.Gravada g = exigirGravada();
        enviar(g, montar(g, LocalDate.now()));
    }

    /** Manda sem segurar quem esta na tela. Desligado ou com falha, nada acontece alem do registro do erro. */
    public void avisarDepois(String texto) {
        TelegramRepository.Gravada g = repository.buscar().filter(TelegramRepository.Gravada::ligado).orElse(null);
        if (g == null) {
            return;
        }
        CompletableFuture.runAsync(() -> {
            try {
                enviar(g, texto);
            } catch (RuntimeException e) {
                log.warn("Falha ao avisar pelo Telegram: {}", e.getMessage());
            }
        });
    }

    @Scheduled(initialDelayString = "PT1M", fixedDelayString = "PT5M")
    public void verificar() {
        try {
            verificar(LocalDateTime.now());
        } catch (RuntimeException e) {
            log.warn("Falha ao avisar pelo Telegram: {}", e.getMessage());
        }
    }

    void verificar(LocalDateTime agora) {
        TelegramRepository.Gravada g = repository.buscar().filter(TelegramRepository.Gravada::ligado).orElse(null);
        if (g == null) {
            return;
        }
        try {
            avisarFalhaDoBackup(g);
            if (agora.getHour() >= g.hora() && !agora.toLocalDate().equals(g.ultimoEnvio())) {
                enviar(g, montar(g, agora.toLocalDate()));
                repository.registrarEnvio(agora.toLocalDate());
            }
        } catch (IllegalArgumentException | IllegalStateException e) {
            repository.registrarErro(e.getMessage().length() > 500 ? e.getMessage().substring(0, 500)
                    : e.getMessage());
        }
    }

    private void avisarFalhaDoBackup(TelegramRepository.Gravada g) {
        if (!g.backup()) {
            return;
        }
        List<Backup.Execucao> ultimas = backup.situacao().execucoes();
        if (ultimas.isEmpty()) {
            return;
        }
        Backup.Execucao ultima = ultimas.get(0);
        String erro = ultima.sucesso() ? ultima.copiaErro() : ultima.erro();
        if (erro == null || Integer.valueOf(ultima.id()).equals(g.falhaAvisada())) {
            return;
        }
        enviar(g, "StoreBase: " + (ultima.sucesso() ? "a cópia do backup falhou." : "o backup falhou.") + "\n"
                + erro);
        repository.registrarFalhaAvisada(ultima.id());
    }

    /** O resumo de todas as empresas ativas. */
    String montar(TelegramRepository.Gravada g, LocalDate dia) {
        StringBuilder texto = new StringBuilder("StoreBase, resumo de ")
                .append(DateTimeFormatter.ofPattern("dd/MM/yyyy").format(dia));
        Contexto.Local antes = Contexto.atual();
        try {
            List<Empresa> ativas = empresas.listar().stream().filter(Empresa::ativa).toList();
            for (Empresa empresa : ativas) {
                Contexto.usar(new Contexto.Local(empresa.id(), empresa.esquema()));
                if (ativas.size() > 1) {
                    texto.append("\n\n== ").append(empresa.nome()).append(" ==");
                }
                resumir(texto, g, dia);
            }
        } finally {
            Contexto.usar(antes);
        }
        if (g.backup()) {
            Backup.Estado estado = backup.situacao().estado();
            texto.append("\n\nBackup: ").append(switch (estado) {
                case EM_DIA -> "em dia.";
                case FALHOU -> "a última tentativa FALHOU.";
                case ATRASADO -> "ATRASADO.";
                case COPIA_FALHOU -> "feito, mas a cópia FALHOU.";
                case DESLIGADO -> "automático desligado.";
            });
        }
        return texto.length() > TAMANHO_MENSAGEM ? texto.substring(0, TAMANHO_MENSAGEM) + "..." : texto.toString();
    }

    private void resumir(StringBuilder texto, TelegramRepository.Gravada g, LocalDate dia) {
        if (g.vendas()) {
            ExportacaoRepository.Total v = consultas.vendasDoDia(dia);
            texto.append("\n\nVendas: ").append(v.quantidade()).append(", ").append(reais(v.valor()));
        }
        if (g.contas()) {
            for (boolean aPagar : new boolean[]{true, false}) {
                String tabela = aPagar ? "conta_pagar" : "conta_receber";
                ExportacaoRepository.Total hoje = consultas.contas(tabela, dia, false);
                ExportacaoRepository.Total atrasadas = consultas.contas(tabela, dia, true);
                texto.append("\n").append(aPagar ? "A pagar" : "A receber").append(": vence hoje ")
                        .append(hoje.quantidade()).append(" (").append(reais(hoje.valor()))
                        .append("), atrasadas ").append(atrasadas.quantidade()).append(" (")
                        .append(reais(atrasadas.valor())).append(")");
                if (g.nomes()) {
                    consultas.nomesDasContas(aPagar, dia).forEach(nome -> texto.append("\n  - ").append(nome));
                }
            }
        }
        if (g.estoque()) {
            List<Produto> criticos = produtos.listarEstoqueBaixo(null).stream()
                    .filter(p -> p.getSituacaoEstoque() == SituacaoEstoque.CRITICO).toList();
            texto.append("\nEstoque crítico: ").append(criticos.size());
            List<String> linhas = new ArrayList<>();
            criticos.stream().limit(10).forEach(p -> linhas.add("\n  - " + p.getNome() + " ("
                    + Quantidade.formatar(p.getQuantidadeEstoque()) + ")"));
            linhas.forEach(texto::append);
            if (criticos.size() > linhas.size()) {
                texto.append("\n  - e mais ").append(criticos.size() - linhas.size());
            }
        }
    }

    private static String reais(BigDecimal valor) {
        return NumberFormat.getCurrencyInstance(Locale.forLanguageTag("pt-BR")).format(Dinheiro.arredondar(valor))
                .replace('\u00a0', ' ');
    }

    private TelegramRepository.Gravada exigirGravada() {
        return repository.buscar().filter(g -> g.token() != null)
                .orElseThrow(() -> new IllegalArgumentException("Salve antes o token do bot."));
    }

    private String token(TelegramRepository.Gravada g) {
        return chave.decifrar(g.token(), CONTEXTO_CIFRA).orElseThrow(() -> new IllegalArgumentException(
                "O token foi gravado com outra chave. Digite o token de novo."));
    }

    private void enviar(TelegramRepository.Gravada g, String texto) {
        if (g.chatId() == null) {
            throw new IllegalArgumentException("Salve antes a conversa que vai receber.");
        }
        chamar(token(g), "sendMessage", Map.of("chat_id", g.chatId(), "text", texto));
    }

    /** As mensagens de erro do ClienteHttp nao trazem o endereco, onde vai o token. */
    private JsonNode chamar(String token, String metodo, Object corpo) {
        try {
            return http.enviar("Telegram", corpo == null ? "GET" : "POST", endereco + "/bot" + token + "/" + metodo,
                    Map.of(), corpo);
        } catch (ClienteHttp.Falha e) {
            throw new IllegalArgumentException(e.status() == 401 || e.status() == 404
                    ? "O Telegram não reconheceu o token do bot." : e.getMessage());
        }
    }

    private static String conferirToken(String token) {
        String limpo = token.strip();
        if (!TOKEN.matcher(limpo).matches()) {
            throw new IllegalArgumentException("O token do bot está incompleto. Copie inteiro do BotFather.");
        }
        return limpo;
    }
}
