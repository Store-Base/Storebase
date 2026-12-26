package com.storebase.service;

import com.storebase.model.Cliente;
import com.storebase.model.CodigosVenda;
import com.storebase.model.ConfiguracaoTributaria;
import com.storebase.model.Emitente;
import com.storebase.model.ItemCalculo;
import com.storebase.model.OperacaoFiscal;
import com.storebase.model.Produto;
import com.storebase.model.RegimeTributario;
import com.storebase.model.RegraTributaria;
import com.storebase.model.ResultadoImposto;
import com.storebase.model.SimulacaoEntrada;
import com.storebase.model.SimulacaoTributos;
import com.storebase.model.Tributo;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.repository.ClienteRepository;
import com.storebase.repository.ConfiguracaoTributariaRepository;
import com.storebase.repository.EmitenteRepository;
import com.storebase.repository.MatrizTributariaRepository;
import com.storebase.repository.ProdutoRepository;
import com.storebase.util.CondicaoPagamento;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

/**
 * Tributos da venda ainda aberta, usados tambem para gravar a venda. O que falta no cadastro vira aviso e nao impede a venda (D19).
 */
@Service
public class SimulacaoTributosService {

    /**
     * IBS, CBS e IS so passam a ser cobrados nesta data (acordo homologado no STF em 21/12/2026, que ainda vai
     * ao plenario). Ela pode mudar, e por isso tambem fica em Configuracoes.
     */
    static final LocalDate INICIO_COBRANCA = LocalDate.of(2027, 3, 1);

    @Autowired
    private com.storebase.repository.ClienteEnderecoRepository enderecoRepository;

    @Autowired
    private AuditoriaService auditoria;

    @Autowired
    private ConfiguracaoTributariaRepository configuracaoRepository;
    @Autowired
    private EmitenteRepository emitenteRepository;
    @Autowired
    private ClienteRepository clienteRepository;
    @Autowired
    private ProdutoRepository produtoRepository;
    @Autowired
    private MatrizTributariaRepository matrizRepository;
    @Autowired
    private CalculadoraTributariaService calculadora;
    @Autowired
    private CodigosFiscaisService codigosService;

    private record Destino(String uf, String codigoIbge) {
    }

    public ConfiguracaoTributaria buscarConfiguracao() {
        return new ConfiguracaoTributaria(configuracaoRepository.reformaAtiva(), inicioCobranca());
    }

    @Transactional
    public void salvarConfiguracao(ConfiguracaoTributaria configuracao) {
        if (configuracao.reformaAtiva() == null) {
            throw new IllegalArgumentException("Informe se o cálculo dos impostos fica ativo.");
        }
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.CONFIGURACAO_TRIBUTARIA, 1);
        configuracaoRepository.salvar(configuracao.reformaAtiva(),
                configuracao.inicioCobranca() == null ? inicioCobranca() : configuracao.inicioCobranca());
        auditoria.registrar(antes);
    }

    private LocalDate inicioCobranca() {
        return configuracaoRepository.inicioCobranca().orElse(INICIO_COBRANCA);
    }

    public SimulacaoTributos simular(SimulacaoEntrada entrada) {
        if (entrada.itens() == null || entrada.itens().isEmpty()) {
            throw new IllegalArgumentException("Informe ao menos um item.");
        }
        if (!configuracaoRepository.reformaAtiva()) {
            return new SimulacaoTributos(false, List.of(), null, List.of(), null);
        }

        List<Produto> produtos = new ArrayList<>();
        List<BigDecimal> valores = new ArrayList<>();
        BigDecimal nosItens = BigDecimal.ZERO;
        for (SimulacaoEntrada.Item item : entrada.itens()) {
            Produto produto = buscarProduto(item);
            produtos.add(produto);
            BigDecimal quantidade = item.quantidade();
            BigDecimal preco = preco(item, produto);
            BigDecimal descontoUnitario = descontoUnitario(item, produto, preco);
            valores.add(preco.subtract(descontoUnitario).multiply(quantidade));
            nosItens = nosItens.add(descontoUnitario.multiply(quantidade));
        }
        // O que ja saiu de cada item nao entra na divisao: so se divide o desconto dado no total.
        BigDecimal noTotal = entrada.desconto() == null
                ? BigDecimal.ZERO : dinheiro(entrada.desconto()).subtract(nosItens);
        CondicaoPagamento.validarDesconto(noTotal,
                valores.stream().reduce(BigDecimal.ZERO, BigDecimal::add));
        List<BigDecimal> liquidos = calculadora.ratearDesconto(valores, noTotal);

        List<String> avisos = new ArrayList<>();
        Optional<Emitente> emitente = emitenteRepository.buscar();
        Optional<Destino> destino = definirDestino(entrada, emitente, avisos);
        LocalDate hoje = LocalDate.now();
        LocalDate inicio = inicioCobranca();
        Set<Tributo> somam = emitente.map(e -> definirSoma(e, !hoje.isBefore(inicio))).orElse(Set.of());
        List<CodigosVenda.Item> codigos = codigosService.conferir(entrada).itens();
        List<SimulacaoTributos.Item> itens = new ArrayList<>();
        for (int i = 0; i < produtos.size(); i++) {
            Produto produto = produtos.get(i);
            RegraTributaria regra = destino.flatMap(d -> buscarRegra(produto, d, hoje, avisos)).orElse(null);
            OperacaoFiscal operacao = codigos.isEmpty() ? OperacaoFiscal.SEM_DADOS
                    : new OperacaoFiscal(codigos.get(i).cfop(), codigos.get(i).cst(), somam);
            itens.add(montarItem(produto, entrada.itens().get(i).quantidade(), liquidos.get(i), regra, operacao));
        }
        return new SimulacaoTributos(true, itens, somar(itens), avisos, hoje.isBefore(inicio) ? inicio : null);
    }

    /**
     * O que o regime deixa somar ao total. No Simples, o IPI, o IBS e a CBS vao na guia unica; acima do
     * sublimite, so o IBS sai dela. O MEI paga valor fixo e nao cobra nenhum.
     */
    Set<Tributo> somaHoje(Emitente emitente) {
        return definirSoma(emitente, !LocalDate.now().isBefore(inicioCobranca()));
    }

    private static Set<Tributo> definirSoma(Emitente emitente, boolean reformaCobrada) {
        int crt = emitente.crt();
        if (crt == RegimeTributario.CRT_MEI) {
            return Set.of();
        }
        Set<Tributo> somam = EnumSet.of(Tributo.ICMS_ST);
        if (crt == RegimeTributario.CRT_NORMAL) {
            somam.add(Tributo.IPI);
        }
        if (reformaCobrada) {
            somam.add(Tributo.IS);
            boolean regular = RegimeTributario.REGULAR.equals(emitente.regimeIbsCbs());
            if (regular) {
                somam.add(Tributo.CBS);
            }
            if (regular || crt == RegimeTributario.CRT_EXCESSO) {
                somam.add(Tributo.IBS);
            }
        }
        return somam;
    }

    private Produto buscarProduto(SimulacaoEntrada.Item item) {
        if (item == null || item.produtoId() == null) {
            throw new IllegalArgumentException("Informe o produto de cada item.");
        }
        Produto produto = produtoRepository.buscarPorId(item.produtoId())
                .orElseThrow(() -> new IllegalArgumentException("Produto não encontrado com id: " + item.produtoId()));
        if (item.quantidade() == null || item.quantidade().signum() <= 0) {
            throw new IllegalArgumentException("Quantidade deve ser maior que zero para o produto: " + produto.getNome());
        }
        return produto;
    }

    private static BigDecimal preco(SimulacaoEntrada.Item item, Produto produto) {
        BigDecimal preco = item.precoUnitario() == null
                ? produto.getPrecoVigente() : item.precoUnitario();
        if (preco.signum() < 0) {
            throw new IllegalArgumentException("O preço não pode ser negativo no produto: " + produto.getNome());
        }
        return dinheiro(preco);
    }

    private static BigDecimal descontoUnitario(SimulacaoEntrada.Item item, Produto produto, BigDecimal preco) {
        if (item.descontoUnitario() == null) {
            return BigDecimal.ZERO;
        }
        BigDecimal desconto = dinheiro(item.descontoUnitario());
        if (desconto.signum() < 0 || desconto.compareTo(preco) > 0) {
            throw new IllegalArgumentException("O desconto de " + produto.getNome()
                    + " deve ficar entre zero e o preço do produto.");
        }
        return desconto;
    }

    /** Vazio quando nao da para saber o destino: a venda inteira fica sem tributo, com um aviso so. */
    private Optional<Destino> definirDestino(SimulacaoEntrada entrada, Optional<Emitente> emitente,
                                             List<String> avisos) {
        if (emitente.filter(e -> RegimeTributario.SIMPLES.equals(e.regimeIbsCbs())).isPresent()) {
            avisos.add("A loja recolhe IBS e CBS dentro do Simples Nacional. Os valores da matriz tributária são só "
                    + "uma referência e podem não ser os que a loja recolhe.");
        }

        Optional<Cliente> cliente = Optional.empty();
        if (entrada.clienteId() != null) {
            cliente = Optional.of(enderecoRepository.aplicar(clienteRepository.buscarPorId(entrada.clienteId())
                    .orElseThrow(() -> new IllegalArgumentException(
                            "Cliente não encontrado com id: " + entrada.clienteId())), entrada.enderecoId()));
            if (Boolean.TRUE.equals(cliente.get().getOrgaoPublico())) {
                avisos.add("O cliente é órgão público, e a simulação não aplica o redutor das compras públicas.");
            }
        }

        if (!entrada.entrega()) {
            if (emitente.isEmpty()) {
                avisos.add("Os dados fiscais da loja não foram cadastrados em Configurações. "
                        + "Sem eles, os tributos não são calculados.");
            }
            return emitente.map(e -> new Destino(e.uf(), e.codigoIbge()));
        }
        if (cliente.isEmpty()) {
            avisos.add("Escolha o cliente para calcular os tributos do pedido de venda com entrega.");
            return Optional.empty();
        }
        String uf = cliente.get().getUf();
        String codigoIbge = cliente.get().getCodigoIbge();
        if (vazio(uf) || vazio(codigoIbge)) {
            avisos.add("O cliente está sem UF e código IBGE no endereço. Sem eles, os tributos da entrega "
                    + "não são calculados.");
            return Optional.empty();
        }
        return Optional.of(new Destino(uf, codigoIbge));
    }

    private Optional<RegraTributaria> buscarRegra(Produto produto, Destino destino, LocalDate data,
                                                  List<String> avisos) {
        // Cadastro antigo pode ter NCM em outro formato.
        if (produto.getNcm() == null || !produto.getNcm().matches("\\d{8}")) {
            avisos.add(produto.getNome() + ": produto sem NCM de 8 dígitos.");
            return Optional.empty();
        }
        Optional<RegraTributaria> regra = matrizRepository.buscarVigente(
                produto.getNcm(), destino.uf(), destino.codigoIbge(), data);
        if (regra.isEmpty()) {
            avisos.add(produto.getNome() + ": nenhuma regra vigente na matriz tributária para o NCM "
                    + produto.getNcm() + " em " + destino.uf() + ".");
        }
        return regra;
    }

    private SimulacaoTributos.Item montarItem(Produto produto, BigDecimal quantidade, BigDecimal valor,
                                              RegraTributaria regra, OperacaoFiscal operacao) {
        if (regra == null) {
            return new SimulacaoTributos.Item(produto.getId(), produto.getNome(), produto.getNcm(),
                    null, null, operacao.cfop(), operacao.cst(), null, valor, null);
        }
        ResultadoImposto tributos = calculadora.calcular(
                new ItemCalculo(quantidade, valor, Boolean.TRUE.equals(produto.getIncideImpostoSeletivo())), regra,
                operacao);
        return new SimulacaoTributos.Item(produto.getId(), produto.getNome(), produto.getNcm(),
                regra.cstIbsCbs(), regra.cClassTrib(), operacao.cfop(),
                operacao.cst() == null ? regra.cstIcms() : operacao.cst(), regra.cstIpi(), valor, tributos);
    }

    static SimulacaoTributos.Totais somar(List<SimulacaoTributos.Item> itens) {
        BigDecimal produtos = itens.stream().map(SimulacaoTributos.Item::valor)
                .reduce(dinheiro(BigDecimal.ZERO), BigDecimal::add);
        BigDecimal cbs = somar(itens, ResultadoImposto::valorCbs);
        BigDecimal ibsUf = somar(itens, ResultadoImposto::valorIbsUf);
        BigDecimal ibsMun = somar(itens, ResultadoImposto::valorIbsMun);
        BigDecimal is = somar(itens, ResultadoImposto::valorIs);
        BigDecimal icms = somar(itens, ResultadoImposto::valorIcms);
        BigDecimal ipi = somar(itens, ResultadoImposto::valorIpi);
        BigDecimal icmsSt = somar(itens, ResultadoImposto::valorIcmsSt);
        BigDecimal somado = somar(itens, ResultadoImposto::valorSomado);
        Set<Tributo> somados = EnumSet.noneOf(Tributo.class);
        itens.stream().filter(item -> item.tributos() != null).forEach(item -> somados.addAll(item.tributos().somados()));
        BigDecimal reforma = cbs.add(ibsUf).add(ibsMun).add(is);
        return new SimulacaoTributos.Totais(produtos, cbs, ibsUf, ibsMun, is, icms, icmsSt, ipi,
                reforma, icms.add(icmsSt).add(ipi), somado, produtos.add(somado), somados);
    }

    private static BigDecimal somar(List<SimulacaoTributos.Item> itens,
                                    Function<ResultadoImposto, BigDecimal> campo) {
        return itens.stream().map(SimulacaoTributos.Item::tributos).filter(Objects::nonNull)
                .map(campo).reduce(dinheiro(BigDecimal.ZERO), BigDecimal::add);
    }

    private static BigDecimal dinheiro(BigDecimal valor) {
        return valor.setScale(2, RoundingMode.HALF_UP);
    }

    private static boolean vazio(String valor) {
        return valor == null || valor.isBlank();
    }
}
