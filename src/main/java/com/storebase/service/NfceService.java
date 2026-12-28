package com.storebase.service;

import com.storebase.model.Cliente;
import com.storebase.model.ConfiguracaoNfce;
import com.storebase.model.Emitente;
import com.storebase.model.FormaPagamento;
import com.storebase.model.ItemVenda;
import com.storebase.model.Nfce;
import com.storebase.model.NotaManual;
import com.storebase.model.Produto;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.model.SimulacaoTributos;
import com.storebase.model.Venda;
import com.storebase.nfce.AssinadorNfce;
import com.storebase.nfce.AutorizadorNfce;
import com.storebase.nfce.CertificadoNfce;
import com.storebase.nfce.DadosNfce;
import com.storebase.nfce.LeitorCupom;
import com.storebase.nfce.MontadorNfce;
import com.storebase.nfce.XmlUtil;
import com.storebase.repository.ClienteRepository;
import com.storebase.repository.DevolucaoRepository;
import com.storebase.repository.FormaPagamentoRepository;
import com.storebase.repository.NfceRepository;
import com.storebase.repository.NfeRepository;
import com.storebase.repository.ProdutoRepository;
import com.storebase.util.TextoUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/** NFC-e simulada das vendas: monta, assina, valida e "autoriza" sem sair da maquina. */
@Service
public class NfceService {

    /** A loja de mentira, usada enquanto os dados fiscais da loja nao forem preenchidos. */
    public static final Emitente LOJA_FICTICIA = new Emitente("LOJA FICTICIA PARA TESTES LTDA", "99999999000191",
            "SP", "3550308", 1, "SIMPLES", null);

    /** tPag da NF-e para as formas que vem com o sistema. As demais saem como 99, com o nome. */
    private static final Map<String, String> CODIGOS_PAGAMENTO = Map.of("DINHEIRO", "01", "CARTAO_CREDITO", "03",
            "CARTAO_DEBITO", "04", "BOLETO", "15", "PIX", "17");

    private final SecureRandom sorteio = new SecureRandom();

    @Autowired
    private com.storebase.repository.ClienteEnderecoRepository enderecoRepository;

    @Autowired
    private NfceRepository nfceRepository;
    @Autowired
    private NfeRepository nfeRepository;
    @Autowired
    private VendaService vendaService;
    @Autowired
    private EmitenteService emitenteService;
    @Autowired
    private ProdutoRepository produtoRepository;
    @Autowired
    private ClienteRepository clienteRepository;
    @Autowired
    private FormaPagamentoRepository formaPagamentoRepository;
    @Autowired
    private DevolucaoRepository devolucaoRepository;
    @Autowired
    private RateioVendaService rateio;
    @Autowired
    private TributosVendaService tributosService;
    @Autowired
    private CertificadoNfce certificado;
    @Autowired
    private AutorizadorNfce autorizador;
    @Autowired
    private AuditoriaService auditoria;

    public ConfiguracaoNfce configuracao() {
        return nfceRepository.buscarConfiguracao();
    }

    @Transactional
    public void salvarConfiguracao(ConfiguracaoNfce c) {
        String ie = c.inscricaoEstadual() == null ? "" : c.inscricaoEstadual().replaceAll("[.\\s/-]", "").toUpperCase();
        if (!ie.matches("\\d{2,14}|ISENTO")) {
            throw new IllegalArgumentException("A inscrição estadual deve ter de 2 a 14 números, ou ISENTO.");
        }
        String cep = c.cep() == null ? "" : c.cep().replaceAll("\\D", "");
        if (cep.length() != 8) {
            throw new IllegalArgumentException("O CEP deve ter 8 números.");
        }
        if (c.serie() == null || c.serie() < 1 || c.serie() > 999) {
            throw new IllegalArgumentException("A série deve ficar entre 1 e 999.");
        }
        int usado = nfceRepository.maiorNumero(c.serie());
        if (c.proximoNumero() == null || c.proximoNumero() <= usado || c.proximoNumero() > 999_999_999) {
            throw new IllegalArgumentException("O próximo número deve ser maior que " + usado
                    + ", o último usado nesta série.");
        }
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.CONFIGURACAO_NFCE, 1);
        nfceRepository.salvarConfiguracao(new ConfiguracaoNfce(c.ativa(), c.serie(), c.proximoNumero(), ie,
                obrigatorio(c.logradouro(), "o logradouro", 2), obrigatorio(c.numero(), "o número", 1),
                obrigatorio(c.bairro(), "o bairro", 2), obrigatorio(c.municipio(), "o município", 2), cep));
        auditoria.registrar(antes);
    }

    private static String obrigatorio(String valor, String nome, int minimo) {
        String texto = TextoUtil.limitar(valor, 60);
        if (texto == null || texto.length() < minimo) {
            throw new IllegalArgumentException("Informe " + nome + " da loja.");
        }
        return texto;
    }

    /** Emite a NFC-e da venda. Cada venda tem no maximo uma. */
    @Transactional
    public Nfce emitir(int vendaId, int funcionarioId) {
        ConfiguracaoNfce config = nfceRepository.buscarConfiguracao();
        if (!config.ativa()) {
            throw new IllegalArgumentException("A NFC-e simulada está desligada em Configurações.");
        }
        // Travada antes de ler: um cancelamento ou outra emissao ao mesmo tempo espera esta terminar.
        devolucaoRepository.travarVenda(vendaId);
        Venda venda = vendaService.buscarPorId(vendaId);
        if (venda.isCancelada()) {
            throw new IllegalArgumentException("Este pedido de venda foi cancelado.");
        }
        if (nfceRepository.buscarPorVenda(vendaId).isPresent()) {
            throw new IllegalArgumentException("Este pedido de venda já tem NFC-e.");
        }
        if (nfeRepository.buscarDaVenda(vendaId).filter(nota -> nota.canceladaEm() == null).isPresent()) {
            throw new IllegalArgumentException("Este pedido de venda já tem NF-e.");
        }

        Cliente cliente = venda.getCliente() == null ? null
                : enderecoRepository.aplicar(clienteRepository.buscarPorId(venda.getCliente().getId()).orElse(null),
                        venda.getEnderecoId());
        Map<Integer, SimulacaoTributos.Item> tributos = tributosService.buscar(vendaId).itens().stream()
                .collect(Collectors.toMap(SimulacaoTributos.Item::produtoId, Function.identity(), (a, b) -> a));
        return completar(montar(config, venda, vendaId, cliente, tributos, funcionarioId));
    }

    /** A NFC-e preenchida a mao, sem venda gravada. */
    NotaManual.Emitida emitirManual(Venda venda, Cliente cliente, Map<Integer, SimulacaoTributos.Item> tributos,
                                    int funcionarioId) {
        ConfiguracaoNfce config = nfceRepository.buscarConfiguracao();
        if (!config.ativa()) {
            throw new IllegalArgumentException("A NFC-e simulada está desligada em Configurações.");
        }
        Nfce nota = montar(config, venda, null, cliente, tributos, funcionarioId);
        return new NotaManual.Emitida(nota.chave(), nota.numero(), venda.getValorTotal());
    }

    private Nfce montar(ConfiguracaoNfce config, Venda venda, Integer vendaId, Cliente cliente,
                        Map<Integer, SimulacaoTributos.Item> tributos, int funcionarioId) {
        List<Produto> produtos = venda.getItens().stream().map(ItemVenda::getProduto)
                .map(item -> produtoRepository.buscarPorId(item.getId()).orElseThrow()).toList();
        DadosNfce dados = new DadosNfce(emitenteService.buscar().orElse(LOJA_FICTICIA), config, venda, produtos,
                rateio.dividirDesconto(venda), rateio.valoresPagos(venda), tributos, cliente, pagamentos(venda),
                reservarNumero(config.serie()), sorteio.nextInt(100_000_000),
                OffsetDateTime.now(ZoneId.of("America/Sao_Paulo")));
        MontadorNfce.Montada montada = MontadorNfce.montar(dados);
        String assinada = AssinadorNfce.assinar(montada.documento(), certificado.chaves());
        AutorizadorNfce.Autorizacao autorizacao = autorizador.autorizar(assinada);

        Nfce nfce = new Nfce(vendaId, config.serie(), dados.numero(), montada.chave(), autorizacao.protocolo(),
                dados.emissao().toLocalDateTime(), null, montada.avisos(), autorizacao.xml(), null, null, null);
        nfceRepository.inserir(nfce, funcionarioId);
        return nfce;
    }

    /** Pula os numeros inutilizados. */
    private int reservarNumero(int serie) {
        int numero = nfceRepository.reservarNumero();
        while (nfeRepository.inutilizado(65, serie, numero)) {
            numero = nfceRepository.reservarNumero();
        }
        return numero;
    }

    /** O credito do cliente sai como "credito da loja"; o resto, na forma escolhida. */
    List<DadosNfce.Pagamento> pagamentos(Venda venda) {
        List<DadosNfce.Pagamento> pagamentos = new ArrayList<>();
        BigDecimal credito = venda.getCreditoUsado();
        if (credito.signum() > 0) {
            pagamentos.add(new DadosNfce.Pagamento("05", FormaPagamento.CREDITO_DO_CLIENTE.nome(), credito, false));
        }
        BigDecimal resto = venda.getValorTotal().subtract(credito);
        if (!venda.getPagamentos().isEmpty()) {
            venda.getPagamentos().forEach(parte ->
                    pagamentos.add(pagamento(parte.formaPagamento(), parte.valor())));
        } else if (venda.getSinal() != null) {
            pagamentos.add(pagamento(venda.getSinal().formaPagamento(), venda.getSinal().valor()));
            pagamentos.add(pagamento(venda.getFormaPagamento(), resto.subtract(venda.getSinal().valor())));
        } else if (resto.signum() > 0 || pagamentos.isEmpty()) {
            pagamentos.add(pagamento(venda.getFormaPagamento(), resto));
        }
        return pagamentos;
    }

    private DadosNfce.Pagamento pagamento(String codigoForma, BigDecimal valor) {
        Optional<FormaPagamento> forma = FormaPagamento.SINAL.codigo().equals(codigoForma)
                ? Optional.of(FormaPagamento.SINAL) : formaPagamentoRepository.buscar(codigoForma);
        boolean aPrazo = forma.map(FormaPagamento::aPrazo).orElse(false);
        String codigo = aPrazo ? "05" : CODIGOS_PAGAMENTO.getOrDefault(codigoForma, "99");
        return new DadosNfce.Pagamento(codigo, forma.map(FormaPagamento::nome).orElse(codigoForma), valor, aPrazo);
    }

    public Optional<Nfce> buscarPorVenda(int vendaId) {
        return nfceRepository.buscarPorVenda(vendaId).map(NfceService::completar);
    }

    private static Nfce completar(Nfce nfce) {
        var raiz = XmlUtil.ler(nfce.xml()).getDocumentElement();
        return new Nfce(nfce.vendaId(), nfce.serie(), nfce.numero(), nfce.chave(), nfce.protocolo(),
                nfce.emitidaEm(), nfce.canceladaEm(), nfce.avisos(), nfce.xml(), XmlUtil.texto(raiz, "qrCode"),
                XmlUtil.texto(raiz, "urlChave"), LeitorCupom.ler(nfce.xml()));
    }
}
