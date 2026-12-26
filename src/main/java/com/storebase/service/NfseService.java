package com.storebase.service;

import com.storebase.model.Cliente;
import com.storebase.model.Emitente;
import com.storebase.model.NotaManual;
import com.storebase.model.NotaServico;
import com.storebase.model.OrdemServico;
import com.storebase.model.Retencao;
import com.storebase.repository.ClienteRepository;
import com.storebase.repository.NfseRepository;
import com.storebase.repository.OrdemServicoRepository;
import com.storebase.util.Dinheiro;
import com.storebase.util.DocumentoUtil;
import com.storebase.util.TextoUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * NFS-e simulada: nada e enviado a prefeitura nem ao ambiente nacional. A chave tem os 50 digitos do padrao
 * nacional, mas o XML e proprio do StoreBase e nao segue o leiaute oficial.
 */
@Service
public class NfseService {

    private static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");

    private final SecureRandom sorteio = new SecureRandom();

    @Autowired
    private NfseRepository repository;
    @Autowired
    private OrdemServicoRepository ordemRepository;
    @Autowired
    private ClienteRepository clienteRepository;
    @Autowired
    private EmitenteService emitenteService;
    @Autowired
    private ContaReceberService contaReceberService;
    @Autowired
    private NotaManualService notaManualService;
    @Autowired
    private RetencaoService retencaoService;

    public NotaServico.Configuracao configuracao() {
        return repository.configuracao();
    }

    @Transactional
    public void salvarConfiguracao(NotaServico.Configuracao c) {
        if (c.serie() == null || c.serie() < 1 || c.serie() > 49999) {
            throw new IllegalArgumentException("A série deve ficar entre 1 e 49999, a faixa de sistema próprio.");
        }
        int usado = repository.maiorNumero(c.serie());
        if (c.proximoNumero() == null || c.proximoNumero() <= usado || c.proximoNumero() > 999_999_999) {
            throw new IllegalArgumentException("O próximo número deve ser maior que " + usado
                    + ", o último usado nesta série.");
        }
        repository.salvarConfiguracao(new NotaServico.Configuracao(c.ativa(), c.serie(), c.proximoNumero(),
                TextoUtil.limitar(c.inscricaoMunicipal(), 20), ServicoService.codigo(c.codigoPadrao()),
                ServicoService.aliquota(c.aliquotaPadrao())));
    }

    public List<NotaServico> daOrdem(int ordemId) {
        return repository.daOrdem(ordemId);
    }

    public List<NotaServico> listar(LocalDate inicio, LocalDate fim) {
        LocalDate ate = fim == null ? LocalDate.now() : fim;
        LocalDate de = inicio == null ? ate.withDayOfMonth(1) : inicio;
        if (de.isAfter(ate)) {
            throw new IllegalArgumentException("A data inicial é depois da final.");
        }
        return repository.listar(de, ate);
    }

    public List<NotaServico.Pendente> pendentes() {
        return repository.pendentes();
    }

    public NotaServico buscar(int id) {
        return repository.buscar(id).orElseThrow(() -> new IllegalArgumentException("NFS-e não encontrada."));
    }

    private record Grupo(String codigo, BigDecimal aliquota) {
    }

    /**
     * Emite a nota do servico de uma ordem entregue. A nota leva um codigo de servico so: com codigos ou aliquotas
     * diferentes na ordem, sai uma nota para cada.
     */
    @Transactional
    public List<NotaServico> emitir(int ordemId, int funcionarioId) {
        NotaServico.Configuracao config = ativa();
        ordemRepository.travar(ordemId);
        OrdemServico ordem = ordemRepository.buscarPorId(ordemId)
                .orElseThrow(() -> new IllegalArgumentException("Ordem de serviço não encontrada."));
        if (ordem.status() != OrdemServico.Status.ENTREGUE) {
            throw new IllegalArgumentException("A NFS-e sai depois que a ordem é entregue.");
        }
        if (ordem.valorServico().signum() == 0) {
            throw new IllegalArgumentException("Esta ordem não tem serviço cobrado.");
        }
        if (repository.daOrdem(ordemId).stream().anyMatch(n -> n.canceladaEm() == null)) {
            throw new IllegalArgumentException("Esta ordem já tem NFS-e.");
        }
        List<OrdemServico.ItemServico> itens = ordem.servicos().isEmpty()
                // Ordem com a mao de obra em um valor so.
                ? List.of(new OrdemServico.ItemServico(null, TextoUtil.limitar(ordem.servico() == null
                        ? "Serviço em " + ordem.equipamento() : ordem.servico(), 200), 1, ordem.valorServico(),
                        null, null))
                : ordem.servicos();
        Map<Grupo, List<OrdemServico.ItemServico>> grupos = agrupar(config, itens);
        Cliente cliente = clienteRepository.buscarPorId(ordem.clienteId()).orElseThrow();
        List<NotaServico> notas = emitir(config, ordem, cliente, grupos, funcionarioId);
        notas = notas.stream().map(nota -> abaterRetido(nota, ordem.contaReceberId(), funcionarioId)).toList();
        ordemRepository.anotar(ordemId, funcionarioId, "NFS-e emitida: " + notas.stream()
                .map(n -> "nº " + n.numero()).reduce((a, b) -> a + ", " + b).orElse(""));
        return notas;
    }

    /** A NFS-e preenchida a mao, sem ordem de servico. Com a conta marcada, o total vai para Baixa a receber. */
    @Transactional
    public List<NotaServico> emitirManual(NotaManual.Servicos pedido, int funcionarioId) {
        NotaServico.Configuracao config = ativa();
        if (pedido.clienteId() == null) {
            throw new IllegalArgumentException("Escolha o cliente.");
        }
        Cliente cliente = clienteRepository.buscarPorId(pedido.clienteId())
                .orElseThrow(() -> new IllegalArgumentException("Cliente não encontrado."));
        if (pedido.servicos() == null || pedido.servicos().isEmpty()) {
            throw new IllegalArgumentException("Informe ao menos um serviço.");
        }
        List<OrdemServico.ItemServico> itens = pedido.servicos().stream().map(item -> {
            String descricao = TextoUtil.limitar(item.descricao(), 200);
            BigDecimal preco = Dinheiro.arredondar(item.precoUnitario());
            if (descricao == null || item.quantidade() <= 0 || preco.signum() <= 0) {
                throw new IllegalArgumentException("Cada serviço precisa de descrição, quantidade e preço.");
            }
            return new OrdemServico.ItemServico(item.servicoId(), descricao, item.quantidade(), preco,
                    ServicoService.codigo(item.codigo()), ServicoService.aliquota(item.aliquotaIss()));
        }).toList();
        List<NotaServico> notas = emitir(config, null, cliente, agrupar(config, itens), funcionarioId);
        if (!pedido.gerarConta()) {
            return notas;
        }
        return notas.stream().map(nota -> {
            int conta = notaManualService.lancarConta(cliente.getId(),
                    "NFS-e " + nota.numero() + ", nota manual", nota.valor(), pedido.vencimento(), funcionarioId);
            repository.ligarConta(nota.id(), conta);
            return abaterRetido(buscar(nota.id()), conta, funcionarioId);
        }).toList();
    }

    /** A conta continua com o valor cheio; a parte retida e quitada sem entrar no caixa nem no banco. */
    private NotaServico abaterRetido(NotaServico nota, Integer contaId, int funcionarioId) {
        BigDecimal retido = nota.retido().total();
        if (contaId != null && retido.signum() > 0) {
            retencaoService.abater(contaId, retido, nota.id(), funcionarioId);
        }
        return buscar(nota.id());
    }

    private NotaServico.Configuracao ativa() {
        NotaServico.Configuracao config = repository.configuracao();
        if (!config.ativa()) {
            throw new IllegalArgumentException("A NFS-e simulada está desligada em Configurações.");
        }
        return config;
    }

    /** A nota leva um codigo de servico e uma aliquota: um grupo para cada par. */
    private static Map<Grupo, List<OrdemServico.ItemServico>> agrupar(NotaServico.Configuracao config,
                                                                      List<OrdemServico.ItemServico> itens) {
        Map<Grupo, List<OrdemServico.ItemServico>> grupos = new LinkedHashMap<>();
        for (OrdemServico.ItemServico item : itens) {
            if (item.getSubtotal().signum() == 0) {
                continue;
            }
            String codigo = item.codigo() != null ? item.codigo() : config.codigoPadrao();
            BigDecimal aliquota = item.aliquotaIss() != null ? item.aliquotaIss() : config.aliquotaPadrao();
            if (codigo == null || aliquota == null) {
                throw new IllegalArgumentException("Falta o código do serviço ou a alíquota do ISS em \""
                        + item.descricao() + "\". Preencha no serviço ou o padrão em Configurações, aba Fiscal.");
            }
            grupos.computeIfAbsent(new Grupo(codigo, aliquota), g -> new ArrayList<>()).add(item);
        }
        return grupos;
    }

    private List<NotaServico> emitir(NotaServico.Configuracao config, OrdemServico ordem, Cliente cliente,
                                     Map<Grupo, List<OrdemServico.ItemServico>> grupos, int funcionarioId) {
        Emitente emitente = emitenteService.buscar().orElse(NfceService.LOJA_FICTICIA);
        List<NotaServico> notas = new ArrayList<>();
        grupos.forEach((grupo, lista) ->
                notas.add(emitir(config, emitente, ordem, cliente, grupo, lista, funcionarioId)));
        return notas;
    }

    private NotaServico emitir(NotaServico.Configuracao config, Emitente emitente, OrdemServico ordem,
                               Cliente cliente, Grupo grupo, List<OrdemServico.ItemServico> itens,
                               int funcionarioId) {
        int numero = repository.reservarNumero();
        OffsetDateTime agora = OffsetDateTime.now(FUSO).truncatedTo(ChronoUnit.SECONDS);
        String chave = chave(emitente, config.serie(), numero, agora, sorteio.nextInt(10_000));
        BigDecimal valor = Dinheiro.somar(itens, OrdemServico.ItemServico::getSubtotal);
        BigDecimal iss = valor.multiply(grupo.aliquota()).movePointLeft(2).setScale(2, RoundingMode.HALF_UP);
        String descricao = TextoUtil.limitar(String.join("; ", itens.stream()
                .map(i -> i.quantidade() + " x " + i.descricao()).toList())
                + (ordem == null ? "." : ". Ordem de serviço " + String.format("%06d", ordem.id()) + "."), 2000);
        List<String> avisos = new ArrayList<>();
        avisos.add("Simulação sem valor fiscal: nada foi enviado à prefeitura nem ao ambiente nacional.");
        if (emitente.crt() == 1 || emitente.crt() == 4) {
            avisos.add("Loja do Simples ou MEI: o ISS é recolhido no DAS; o valor aqui é só informativo.");
        }
        if (cliente.getCpf() == null || cliente.getCpf().isBlank()) {
            avisos.add("Cliente sem CPF ou CNPJ no cadastro.");
        }
        RetencaoService.Calculo retencao = retencaoService.calcular(emitente, cliente, itens, grupo.aliquota(), iss);
        avisos.addAll(retencao.avisos());
        NotaServico nota = new NotaServico(0, ordem == null ? null : ordem.id(), cliente.getId(), cliente.getNome(), cliente.getCpf(),
                config.serie(), numero, chave, descricao, grupo.codigo(), grupo.aliquota(), valor, iss, avisos,
                xml(config, emitente, cliente, chave, numero, agora, grupo, descricao, valor, iss, retencao.retido()),
                null, null, null, null, retencao.retido());
        int id = repository.inserir(nota, funcionarioId);
        if (retencao.retido().total().signum() > 0) {
            retencaoService.gravarNaNota(id, retencao.retido());
        }
        return buscar(id);
    }

    /**
     * Municipio (7), ambiente (1), tipo da inscricao (1), CNPJ (14), numero (13), ano e mes (4), serie (5),
     * codigo (4) e o digito verificador.
     */
    static String chave(Emitente emitente, int serie, int numero, OffsetDateTime data, int codigo) {
        String cnpj = DocumentoUtil.limpar(emitente.cnpj());
        String base = emitente.codigoIbge() + "2" + "2" + "0".repeat(Math.max(0, 14 - cnpj.length())) + cnpj
                + "%013d".formatted(numero) + data.format(DateTimeFormatter.ofPattern("yyMM"))
                + "%05d".formatted(serie) + "%04d".formatted(codigo);
        int soma = 0;
        for (int i = base.length() - 1, peso = 2; i >= 0; i--, peso = peso == 9 ? 2 : peso + 1) {
            soma += (base.charAt(i) - '0') * peso;
        }
        int resto = soma % 11;
        return base + (resto < 2 ? 0 : 11 - resto);
    }

    private static String xml(NotaServico.Configuracao config, Emitente emitente, Cliente cliente, String chave,
                              int numero, OffsetDateTime data, Grupo grupo, String descricao, BigDecimal valor,
                              BigDecimal iss, Retencao.Retido retido) {
        StringBuilder x = new StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
                + "<nfseSimulada aviso=\"SEM VALOR FISCAL\">");
        tag(x, "chave", chave);
        tag(x, "numero", String.valueOf(numero));
        tag(x, "serie", String.valueOf(config.serie()));
        tag(x, "emissao", data.toString());
        x.append("<prestador>");
        tag(x, "cnpj", DocumentoUtil.limpar(emitente.cnpj()));
        tag(x, "nome", emitente.razaoSocial());
        tag(x, "inscricaoMunicipal", config.inscricaoMunicipal());
        tag(x, "municipio", emitente.codigoIbge());
        x.append("</prestador><tomador>");
        tag(x, "documento", cliente.getCpf());
        tag(x, "nome", cliente.getNome());
        x.append("</tomador><servico>");
        tag(x, "codigo", grupo.codigo());
        tag(x, "descricao", descricao);
        tag(x, "valor", valor.toPlainString());
        tag(x, "aliquotaIss", grupo.aliquota().toPlainString());
        tag(x, "valorIss", iss.toPlainString());
        x.append("</servico>");
        if (retido.total().signum() > 0) {
            x.append("<retencoes>");
            tag(x, "irrf", retido.irrf().toPlainString());
            tag(x, "csll", retido.csll().toPlainString());
            tag(x, "pis", retido.pis().toPlainString());
            tag(x, "cofins", retido.cofins().toPlainString());
            tag(x, "inss", retido.inss().toPlainString());
            tag(x, "iss", retido.iss().toPlainString());
            tag(x, "liquido", valor.subtract(retido.total()).toPlainString());
            x.append("</retencoes>");
        }
        return x.append("</nfseSimulada>").toString();
    }

    private static void tag(StringBuilder x, String nome, String valor) {
        if (valor != null && !valor.isBlank()) {
            x.append('<').append(nome).append('>').append(escapar(valor)).append("</").append(nome)
                    .append('>');
        }
    }

    private static String escapar(String texto) {
        return texto.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    @Transactional
    public void cancelar(int id, String justificativa, int funcionarioId) {
        String texto = justificativa == null ? "" : justificativa.replaceAll("\\s+", " ").trim();
        if (texto.length() < 15 || texto.length() > 255) {
            throw new IllegalArgumentException("Escreva a justificativa com 15 a 255 caracteres.");
        }
        NotaServico nota = buscar(id);
        if (repository.cancelar(id, texto) == 0) {
            throw new IllegalArgumentException("Esta NFS-e já foi cancelada.");
        }
        retencaoService.desfazerAbatimentos(id);
        if (nota.contaReceberId() != null) {
            contaReceberService.cancelar(nota.contaReceberId());
        }
        if (nota.ordemId() != null) {
            ordemRepository.anotar(nota.ordemId(), funcionarioId, "NFS-e nº " + nota.numero() + " cancelada");
        }
    }
}
