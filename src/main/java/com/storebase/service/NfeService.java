package com.storebase.service;

import com.storebase.model.Cliente;
import com.storebase.model.ConfiguracaoNfce;
import com.storebase.model.Devolucao;
import com.storebase.model.DevolucaoFornecedor;
import com.storebase.model.Difal;
import com.storebase.model.Emitente;
import com.storebase.model.Fornecedor;
import com.storebase.model.ItemVenda;
import com.storebase.model.NotaFiscal;
import com.storebase.model.NotaManual;
import com.storebase.model.NotaFiscal.Pendencia;
import com.storebase.model.Produto;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.model.ResultadoImposto;
import com.storebase.model.SimulacaoTributos;
import com.storebase.model.Transporte;
import com.storebase.model.Venda;
import com.storebase.nfce.AssinadorNfce;
import com.storebase.nfce.AutorizadorNfce;
import com.storebase.nfce.CertificadoNfce;
import com.storebase.nfce.DadosNfce;
import com.storebase.nfce.DadosNota;
import com.storebase.nfce.MontadorNfce;
import com.storebase.nfce.XmlUtil;
import com.storebase.repository.ClienteRepository;
import com.storebase.repository.DevolucaoRepository;
import com.storebase.repository.EntradaNotaRepository;
import com.storebase.repository.FornecedorRepository;
import com.storebase.repository.NcmRepository;
import com.storebase.repository.NfceRepository;
import com.storebase.repository.NfeRepository;
import com.storebase.repository.ProdutoRepository;
import com.storebase.util.Dinheiro;
import com.storebase.util.DocumentoUtil;
import com.storebase.util.TextoUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/** NF-e (modelo 55) simulada: a da venda e as de devolucao, de cliente e a fornecedor. */
@Service
public class NfeService {

    private final SecureRandom sorteio = new SecureRandom();

    @Autowired
    private com.storebase.repository.ClienteEnderecoRepository enderecoRepository;

    @Autowired
    private NfeRepository repository;
    @Autowired
    private NfceRepository nfceRepository;
    @Autowired
    private NfceService nfceService;
    @Autowired
    private VendaService vendaService;
    @Autowired
    private EmitenteService emitenteService;
    @Autowired
    private ProdutoRepository produtoRepository;
    @Autowired
    private ClienteRepository clienteRepository;
    @Autowired
    private DevolucaoRepository devolucaoRepository;
    @Autowired
    private DevolucaoFornecedorService devolucaoFornecedorService;
    @Autowired
    private EntradaNotaRepository entradaRepository;
    @Autowired
    private FornecedorRepository fornecedorRepository;
    @Autowired
    private NcmRepository ncmRepository;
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
    @Autowired
    private DifalService difalService;

    public NotaFiscal.Configuracao configuracao() {
        return repository.buscarConfiguracao();
    }

    @Transactional
    public void salvarConfiguracao(NotaFiscal.Configuracao c) {
        if (c.serie() == null || c.serie() < 1 || c.serie() > 999) {
            throw new IllegalArgumentException("A série deve ficar entre 1 e 999.");
        }
        int usado = repository.maiorNumero(c.serie());
        if (c.proximoNumero() == null || c.proximoNumero() <= usado || c.proximoNumero() > 999_999_999) {
            throw new IllegalArgumentException("O próximo número deve ser maior que " + usado
                    + ", o último usado nesta série.");
        }
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.CONFIGURACAO_NFE, 1);
        repository.salvarConfiguracao(c);
        auditoria.registrar(antes);
    }

    public Optional<NotaFiscal> buscarDaVenda(int vendaId) {
        return repository.buscarDaVenda(vendaId).map(this::comEventos);
    }

    public Optional<NotaFiscal> buscarDaDevolucao(int devolucaoId) {
        return repository.buscarDaDevolucao(devolucaoId).map(this::comEventos);
    }

    public Optional<NotaFiscal> buscarDaDevolucaoFornecedor(int devolucaoId) {
        return repository.buscarDaDevolucaoFornecedor(devolucaoId).map(this::comEventos);
    }

    public NotaFiscal buscar(int id) {
        return repository.buscarPorId(id).map(this::comEventos)
                .orElseThrow(() -> new IllegalArgumentException("NF-e não encontrada."));
    }

    private NotaFiscal comEventos(NotaFiscal nota) {
        return nota.comEventos(repository.eventos(nota.chave()));
    }

    // ----- venda

    @Transactional
    public NotaFiscal emitirDaVenda(int vendaId, NotaFiscal.Emissao pedido, int funcionarioId) {
        NotaFiscal.Configuracao config = ativa();
        devolucaoRepository.travarVenda(vendaId);
        Venda venda = vendaService.buscarPorId(vendaId);
        if (venda.isCancelada()) {
            throw new IllegalArgumentException("Este pedido de venda foi cancelado.");
        }
        if (nfceRepository.buscarPorVenda(vendaId).filter(n -> n.canceladaEm() == null).isPresent()) {
            throw new IllegalArgumentException("Este pedido de venda já tem NFC-e. Cancele-a antes de emitir a NF-e.");
        }
        if (repository.buscarDaVenda(vendaId).filter(n -> n.canceladaEm() == null).isPresent()) {
            throw new IllegalArgumentException("Este pedido de venda já tem NF-e.");
        }
        Cliente cliente = cliente(venda, pedido == null ? null : pedido.clienteId());
        if (cliente == null) {
            throw new IllegalArgumentException("A NF-e precisa do destinatário. Escolha o cliente.");
        }
        List<String> faltando = faltando(cliente);
        if (!faltando.isEmpty()) {
            throw new IllegalArgumentException("Complete o cadastro do cliente " + cliente.getNome() + ": "
                    + String.join(", ", faltando) + ".");
        }
        Emitente emitente = emitente();
        boolean retirada = pedido != null && pedido.retirada();
        ItensDaVenda itens = itensDaVenda(venda, tributos(vendaId), cliente, emitente, retirada,
                Boolean.TRUE.equals(config.difal()));
        DadosNota.Operacao operacao = new DadosNota.Operacao("55", "VENDA DE MERCADORIA", true, 1, null,
                itens.interestadual(), !itens.contribuinte(), "Pedido de venda " + numeroDaVenda(vendaId) + ".");
        return emitir(config, emitente, operacao, destinatario(cliente), itens.linhas(), transporte(pedido),
                nfceService.pagamentos(venda), itens.avisos(), "VENDA", vendaId, null, null, cliente.getNome(),
                funcionarioId);
    }

    /** A NF-e preenchida a mao, sem venda gravada. */
    NotaManual.Emitida emitirManual(Venda venda, Cliente cliente, Map<Integer, SimulacaoTributos.Item> tributos,
                                    NotaFiscal.Emissao pedido, int funcionarioId) {
        NotaFiscal.Configuracao config = ativa();
        List<String> faltando = faltando(cliente);
        if (!faltando.isEmpty()) {
            throw new IllegalArgumentException("Complete o cadastro do cliente " + cliente.getNome() + ": "
                    + String.join(", ", faltando) + ".");
        }
        Emitente emitente = emitente();
        ItensDaVenda itens = itensDaVenda(venda, tributos, cliente, emitente,
                pedido != null && pedido.retirada(), Boolean.TRUE.equals(config.difal()));
        DadosNota.Operacao operacao = new DadosNota.Operacao("55", "VENDA DE MERCADORIA", true, 1, null,
                itens.interestadual(), !itens.contribuinte(), "Nota preenchida manualmente.");
        NotaFiscal nota = emitir(config, emitente, operacao, destinatario(cliente), itens.linhas(),
                transporte(pedido), nfceService.pagamentos(venda), itens.avisos(), "MANUAL", null, null, null,
                cliente.getNome(), funcionarioId);
        return new NotaManual.Emitida(nota.chave(), nota.numero(), nota.valor());
    }

    private record ItensDaVenda(boolean interestadual, boolean contribuinte, List<DadosNota.Linha> linhas,
                                List<String> avisos) {
    }

    /** Os itens da NF-e da venda, ja com a aliquota interestadual e o DIFAL quando o destino pede. */
    private ItensDaVenda itensDaVenda(Venda venda, Map<Integer, SimulacaoTributos.Item> tributos, Cliente cliente,
                                      Emitente emitente, boolean retirada, boolean calcularDifal) {
        int indicador = destinatario(cliente).indicadorIe();
        boolean contribuinte = indicador != 9;
        boolean outroEstado = !cliente.getUf().equalsIgnoreCase(emitente.uf());
        // Quem compra e leva na loja faz operacao interna; o contribuinte segue pelo destino do cadastro.
        // Venda lancada como entrega em outro estado ja saiu com CFOP 6: nao vira presencial na nota.
        boolean entregue = venda.getItens().stream()
                .anyMatch(i -> i.getCfop() != null && i.getCfop().startsWith("6"));
        boolean interestadual = outroEstado && !(retirada && !contribuinte && !entregue);
        boolean simples = emitente.crt() == 1 || emitente.crt() == 4;
        List<String> avisos = new ArrayList<>();
        if (outroEstado && !interestadual) {
            avisos.add("Venda presencial a consumidor de outro estado: saiu como operação interna, sem DIFAL.");
        }
        if (interestadual) {
            if (simples) {
                avisos.add("Loja do Simples ou MEI: sem DIFAL no pedido de venda a não contribuinte (STF, ADI 5464 e 5469).");
            } else if (contribuinte) {
                avisos.add("Cliente contribuinte do ICMS: a nota sai com a alíquota interestadual, e o DIFAL, se "
                        + "houver, é recolhido pelo comprador no estado dele.");
            } else if (!calcularDifal) {
                avisos.add("O cálculo do DIFAL está desligado em Configurações.");
            } else if (emitente.crt() == 2) {
                avisos.add("Simples com excesso de sublimite: o DIFAL foi calculado; confirme com o contador.");
            }
        }

        List<Produto> produtos = produtos(venda);
        List<BigDecimal> liquidos = rateio.dividirDesconto(venda);
        List<BigDecimal> pagos = rateio.valoresPagos(venda);
        List<Difal.Aliquota> regras = interestadual && !simples && !contribuinte && calcularDifal
                ? difalService.listar() : List.of();
        List<DadosNota.Linha> linhas = new ArrayList<>();
        for (int i = 0; i < venda.getItens().size(); i++) {
            ItemVenda item = venda.getItens().get(i);
            Produto produto = produtos.get(i);
            DadosNota.Linha linha = MontadorNfce.linha(item, produto, item.getQuantidade(),
                    Dinheiro.arredondar(item.getSubtotal()), liquidos.get(i), pagos.get(i),
                    interestadual ? cfopInterestadual(item.getCfop(), contribuinte) : item.getCfop(), item.getCst(),
                    tributos.get(produto.getId()));
            if (interestadual && !simples) {
                linha = paraOutroEstado(linha, emitente.uf(), cliente.getUf(), regras,
                        !contribuinte && calcularDifal, avisos);
            }
            linhas.add(linha);
        }
        return new ItensDaVenda(interestadual, contribuinte, linhas, avisos);
    }

    private static DadosNota.Linha paraOutroEstado(DadosNota.Linha l, String origem, String destino,
                                                   List<Difal.Aliquota> regras, boolean comDifal,
                                                   List<String> avisos) {
        String nome = l.produto().getNome();
        String cst = l.cst() == null ? "" : l.cst();
        if (!cst.equals("00") && !cst.equals("20")) {
            avisos.add(nome + ": CST " + (cst.isEmpty() ? "não informado" : cst) + ", sem alíquota interestadual "
                    + "nem DIFAL calculados.");
            return l;
        }
        if (cst.equals("20")) {
            avisos.add(nome + ": a redução de base de cálculo não foi considerada no ICMS interestadual.");
        }
        int origemDaMercadoria = l.produto().getOrigem() == null ? 0 : l.produto().getOrigem();
        BigDecimal inter = DifalService.interestadual(origem, destino, origemDaMercadoria);
        BigDecimal base = Dinheiro.arredondar(l.baseIcms());
        DadosNota.Destino grupo = null;
        if (comDifal) {
            Difal.Aliquota regra = DifalService.regra(regras, destino, l.produto().getNcm()).orElse(null);
            if (regra == null) {
                avisos.add(nome + ": sem alíquota cadastrada para " + destino + "; o DIFAL não foi calculado.");
            } else {
                BigDecimal diferenca = regra.interna().subtract(inter).max(BigDecimal.ZERO);
                grupo = new DadosNota.Destino(base, regra.fcp(), regra.interna(), inter,
                        DifalService.percentual(base, regra.fcp()), DifalService.percentual(base, diferenca));
            }
        }
        return new DadosNota.Linha(l.produto(), l.quantidade(), l.bruto(), l.desconto(), l.outros(), l.cfop(),
                l.cst(), base, DifalService.percentual(base, inter), l.st(), l.ipiDevolvido(), l.tributos(),
                l.cstIbsCbs(), l.cClassTrib(), new DadosNota.Interestadual(inter, grupo));
    }

    public List<Difal.Resumo> resumoDifal(LocalDate inicio, LocalDate fim) {
        return repository.resumoDifal(inicio, fim);
    }

    // ----- devolucao de cliente

    @Transactional
    public NotaFiscal emitirDevolucaoCliente(int devolucaoId, NotaFiscal.Emissao pedido, int funcionarioId) {
        NotaFiscal.Configuracao config = ativa();
        Devolucao devolucao = devolucaoRepository.buscarPorId(devolucaoId)
                .orElseThrow(() -> new IllegalArgumentException("Devolução não encontrada."));
        devolucaoRepository.travarVenda(devolucao.vendaId());
        if (repository.buscarDaDevolucao(devolucaoId).filter(n -> n.canceladaEm() == null).isPresent()) {
            throw new IllegalArgumentException("Esta devolução já tem nota.");
        }
        Venda venda = vendaService.buscarPorId(devolucao.vendaId());
        Optional<NotaFiscal> nfeDaVenda = repository.buscarDaVenda(venda.getId()).filter(n -> n.canceladaEm() == null);
        String referencia = nfeDaVenda.map(NotaFiscal::chave)
                .or(() -> nfceRepository.buscarPorVenda(venda.getId()).filter(n -> n.canceladaEm() == null)
                        .map(n -> n.chave()))
                .orElseThrow(() -> new IllegalArgumentException(
                        "O pedido de venda não tem NFC-e nem NF-e para a devolução referenciar. Emita a nota do pedido de venda antes."));

        Emitente emitente = emitente();
        ConfiguracaoNfce endereco = endereco();
        List<String> avisos = new ArrayList<>();
        Cliente cliente = cliente(venda, pedido == null ? null : pedido.clienteId());
        DadosNota.Destinatario destinatario;
        String parceiro;
        if (cliente != null && faltando(cliente).isEmpty()) {
            destinatario = destinatario(cliente);
            parceiro = cliente.getNome();
        } else {
            destinatario = aPropriaLoja(emitente, endereco);
            parceiro = cliente == null ? "Consumidor não identificado" : cliente.getNome();
            avisos.add((cliente == null ? "O pedido de venda não tem cliente" : "O cadastro do cliente está incompleto")
                    + ": a nota de entrada saiu com a própria loja como destinatária. Confirme com o contador "
                    + "como o seu estado pede.");
        }
        // A volta segue a ida: NFC-e e venda presencial sao operacoes internas, mesmo com cliente de outro estado.
        Element original = nfeDaVenda.map(n -> XmlUtil.ler(n.xml()).getDocumentElement()).orElse(null);
        boolean interestadual = original != null && "2".equals(XmlUtil.texto(original, "idDest"));

        List<Produto> produtos = produtos(venda);
        List<BigDecimal> liquidos = rateio.dividirDesconto(venda);
        Map<Integer, SimulacaoTributos.Item> tributos = tributos(venda.getId());
        List<DadosNota.Linha> linhas = new ArrayList<>();
        for (Devolucao.Item devolvido : devolucao.itens()) {
            int i = indice(venda, devolvido.produtoId());
            ItemVenda item = venda.getItens().get(i);
            BigDecimal quantidade = devolvido.quantidade();
            BigDecimal total = item.getQuantidade();
            BigDecimal bruto = RateioVendaService.parte(item.getSubtotal(), quantidade, total);
            // O devolvido e acumulado: um centavo de arredondamento nao pode deixar o item negativo.
            BigDecimal liquido = RateioVendaService.parte(liquidos.get(i), quantidade, total).min(devolvido.valor());
            SimulacaoTributos.Item t = tributos.get(devolvido.produtoId());
            ResultadoImposto proporcional = t == null ? null : proporcional(t.tributos(), quantidade, total);
            BigDecimal icms = proporcional == null ? BigDecimal.ZERO : proporcional.valorIcms();
            DadosNota.Interestadual fora = interestadual ? daNotaOriginal(original, i + 1, quantidade, total) : null;
            if (fora != null) {
                icms = DifalService.percentual(liquido, fora.aliquota());
            }
            linhas.add(new DadosNota.Linha(produtos.get(i), devolvido.quantidade(), bruto, bruto.subtract(liquido),
                    devolvido.valor().subtract(liquido), cfopDeDevolucao(item.getCfop(), interestadual),
                    item.getCst(), liquido, icms, null, BigDecimal.ZERO, proporcional,
                    t == null ? null : t.cstIbsCbs(), t == null ? null : t.cClassTrib(), fora));
        }
        DadosNota.Operacao operacao = new DadosNota.Operacao("55", "DEVOLUCAO DE VENDA", false, 4, referencia,
                interestadual, true, "Devolução do pedido de venda " + numeroDaVenda(venda.getId()) + "."
                + (devolucao.motivo() == null ? "" : " Motivo: " + devolucao.motivo()));
        return emitir(config, emitente, operacao, destinatario, linhas, transporte(pedido), semPagamento(), avisos,
                "DEVOLUCAO_CLIENTE", venda.getId(), devolucaoId, null, parceiro, funcionarioId);
    }

    /** A aliquota interestadual e o DIFAL do item na nota da venda, na proporcao do que voltou. */
    private static DadosNota.Interestadual daNotaOriginal(Element nota, int numeroDoItem, BigDecimal quantidade,
                                                          BigDecimal total) {
        NodeList itens = nota.getElementsByTagNameNS(XmlUtil.NFE, "det");
        for (int i = 0; i < itens.getLength(); i++) {
            Element det = (Element) itens.item(i);
            if (!det.getAttribute("nItem").equals(String.valueOf(numeroDoItem))) {
                continue;
            }
            String aliquota = XmlUtil.texto(det, "pICMS");
            if (aliquota == null) {
                return null;
            }
            DadosNota.Destino destino = null;
            if (XmlUtil.texto(det, "vBCUFDest") != null) {
                Function<String, BigDecimal> ler = nome -> new BigDecimal(XmlUtil.texto(det, nome));
                destino = new DadosNota.Destino(
                        RateioVendaService.parte(ler.apply("vBCUFDest"), quantidade, total), ler.apply("pFCPUFDest"),
                        ler.apply("pICMSUFDest"), ler.apply("pICMSInter"),
                        RateioVendaService.parte(ler.apply("vFCPUFDest"), quantidade, total),
                        RateioVendaService.parte(ler.apply("vICMSUFDest"), quantidade, total));
            }
            return new DadosNota.Interestadual(new BigDecimal(aliquota), destino);
        }
        return null;
    }

    // ----- devolucao a fornecedor

    @Transactional
    public NotaFiscal emitirDevolucaoFornecedor(int devolucaoId, NotaFiscal.Emissao pedido, int funcionarioId) {
        NotaFiscal.Configuracao config = ativa();
        DevolucaoFornecedor devolucao = devolucaoFornecedorService.buscarPorId(devolucaoId);
        if (repository.buscarDaDevolucaoFornecedor(devolucaoId).filter(n -> n.canceladaEm() == null).isPresent()) {
            throw new IllegalArgumentException("Esta devolução já tem nota.");
        }
        String chave = entradaRepository.chaveDe(devolucao.entradaId())
                .orElseThrow(() -> new IllegalArgumentException("A entrada não tem a chave de acesso da nota do "
                        + "fornecedor, que a devolução precisa referenciar."));
        Fornecedor fornecedor = fornecedorRepository.buscarPorId(devolucao.fornecedorId()).orElseThrow();
        List<String> faltando = faltando(fornecedor);
        if (!faltando.isEmpty()) {
            throw new IllegalArgumentException("Complete o cadastro do fornecedor " + fornecedor.nome() + ": "
                    + String.join(", ", faltando) + ".");
        }
        Emitente emitente = emitente();
        boolean interestadual = !fornecedor.uf().equalsIgnoreCase(emitente.uf());
        boolean simples = emitente.crt() == 1 || emitente.crt() == 4;
        Map<Integer, EntradaNotaRepository.ImpostosDoItem> impostos =
                entradaRepository.impostos(devolucao.entradaId());

        List<DadosNota.Linha> linhas = new ArrayList<>();
        List<String> avisos = new ArrayList<>();
        BigDecimal icmsDeOrigem = BigDecimal.ZERO;
        BigDecimal baseDeOrigem = BigDecimal.ZERO;
        boolean semImpostos = true;
        for (DevolucaoFornecedor.Item item : devolucao.itens()) {
            EntradaNotaRepository.ImpostosDoItem origem = impostos.get(item.itemEntradaId());
            BigDecimal quantidade = item.quantidade();
            BigDecimal total = origem.quantidade();
            var t = origem.tributos();
            BigDecimal icms = RateioVendaService.parte(t.valorIcms(), quantidade, total);
            BigDecimal base = RateioVendaService.parte(t.baseIcms(), quantidade, total);
            BigDecimal st = RateioVendaService.parte(t.valorSt(), quantidade, total);
            BigDecimal baseSt = RateioVendaService.parte(t.baseSt(), quantidade, total);
            BigDecimal ipi = RateioVendaService.parte(t.valorIpi(), quantidade, total);
            semImpostos &= icms.signum() == 0 && st.signum() == 0 && ipi.signum() == 0;
            icmsDeOrigem = icmsDeOrigem.add(icms);
            baseDeOrigem = baseDeOrigem.add(base);
            BigDecimal bruto = item.valor().subtract(st).subtract(ipi);
            boolean temSt = st.signum() > 0;
            String cfop = (interestadual ? "6" : "5") + (temSt ? "411" : "202");
            String cst = simples ? "900" : icms.signum() > 0 ? "00" : "90";
            Produto produto = produtoRepository.buscarPorId(item.produtoId()).orElseThrow();
            linhas.add(new DadosNota.Linha(produto, item.quantidade(), bruto, BigDecimal.ZERO, BigDecimal.ZERO, cfop,
                    cst, base, icms, temSt ? new DadosNota.SubstituicaoTributaria(baseSt, st) : null, ipi, null, null,
                    null));
        }
        if (semImpostos) {
            avisos.add("A entrada não tem os impostos da nota de origem (digitada, ou sem destaque): a devolução "
                    + "saiu sem destacar ICMS, ST ou IPI.");
        }
        String observacoes = "Devolução da nota " + devolucao.numeroNota() + " do fornecedor."
                + (devolucao.motivo() == null ? "" : " Motivo: " + devolucao.motivo());
        if (simples && icmsDeOrigem.signum() > 0) {
            observacoes += " ICMS da nota de origem: base " + Dinheiro.arredondar(baseDeOrigem) + ", valor "
                    + Dinheiro.arredondar(icmsDeOrigem) + ".";
            avisos.add("Loja do Simples: o ICMS da nota de origem foi informado nas observações.");
        }
        DadosNota.Operacao operacao = new DadosNota.Operacao("55", "DEVOLUCAO DE COMPRA", true, 4, chave,
                interestadual, false, observacoes);
        DadosNota.Destinatario destinatario = new DadosNota.Destinatario(fornecedor.documento(), fornecedor.nome(),
                new DadosNota.Endereco(fornecedor.logradouro(), fornecedor.numero(), null, fornecedor.bairro(),
                        fornecedor.codigoIbge(), fornecedor.cidade(), fornecedor.uf(), fornecedor.cep()),
                indicadorIe(fornecedor.inscricaoEstadual()), soNumeros(fornecedor.inscricaoEstadual()));
        return emitir(config, emitente, operacao, destinatario, linhas, transporte(pedido), semPagamento(), avisos,
                "DEVOLUCAO_FORNECEDOR", null, null, devolucaoId, fornecedor.nome(), funcionarioId);
    }

    // ----- revisao antes da nota

    /** O que falta ou nao combina para emitir a nota da venda, com a tela onde se corrige. */
    public List<Pendencia> revisar(int vendaId, int modelo, Integer clienteId, boolean retirada) {
        Venda venda = vendaService.buscarPorId(vendaId);
        List<Pendencia> lista = new ArrayList<>();
        if (venda.isCancelada()) {
            lista.add(new Pendencia(true, "O pedido de venda foi cancelado.", null));
        }
        boolean ligada = modelo == 55 ? repository.buscarConfiguracao().ativa()
                : nfceRepository.buscarConfiguracao().ativa();
        if (!ligada) {
            lista.add(new Pendencia(true, "A " + (modelo == 55 ? "NF-e" : "NFC-e")
                    + " simulada está desligada.", "/configuracoes"));
        }
        if (emitenteService.buscar().isEmpty()) {
            lista.add(new Pendencia(false, "Os dados fiscais da loja não foram preenchidos: sai uma loja fictícia.",
                    "/configuracoes"));
        }
        if (modelo == 55) {
            Cliente cliente = cliente(venda, clienteId);
            if (cliente == null) {
                lista.add(new Pendencia(true, "Escolha o cliente: a NF-e precisa do destinatário.", null));
            } else if (!faltando(cliente).isEmpty()) {
                lista.add(new Pendencia(true, "Cadastro de " + cliente.getNome() + " incompleto: "
                        + String.join(", ", faltando(cliente)) + ".", "/clientes?editar=" + cliente.getId()));
            } else if (!cliente.getUf().equalsIgnoreCase(emitente().uf())) {
                revisarDestino(venda, cliente, retirada, lista);
            }
        }
        boolean temTabelaNcm = ncmRepository.quantidade() > 0;
        Map<Integer, SimulacaoTributos.Item> tributos = tributos(vendaId);
        List<Produto> produtos = produtos(venda);
        for (int i = 0; i < produtos.size(); i++) {
            Produto produto = produtos.get(i);
            ItemVenda item = venda.getItens().get(i);
            String caminho = "/produtos?editar=" + produto.getId();
            String ncm = produto.getNcm() == null ? "" : produto.getNcm().replaceAll("\\D", "");
            if (ncm.length() != 8) {
                lista.add(new Pendencia(false, produto.getNome() + ": sem NCM de 8 dígitos (sai 00000000).",
                        caminho));
            } else if (temTabelaNcm && !ncmRepository.existe(ncm)) {
                lista.add(new Pendencia(false, produto.getNome() + ": o NCM " + ncm + " não está na tabela.",
                        caminho));
            }
            String cfop = item.getCfop() == null ? "" : item.getCfop().replaceAll("\\D", "");
            String cst = item.getCst() == null ? "" : item.getCst();
            if (cfop.isEmpty()) {
                lista.add(new Pendencia(false, produto.getNome() + ": venda sem CFOP (sai 5102).", caminho));
            }
            if (cst.isEmpty()) {
                lista.add(new Pendencia(false, produto.getNome() + ": venda sem CST ou CSOSN.", caminho));
            } else if (cfop.endsWith("405") != (cst.equals("60") || cst.equals("500")) && !cfop.isEmpty()) {
                lista.add(new Pendencia(false, produto.getNome() + ": CFOP " + cfop + " e CST " + cst
                        + " não combinam (5405 anda com CST 60 ou CSOSN 500).", caminho));
            }
            if (!tributos.containsKey(produto.getId())) {
                lista.add(new Pendencia(false, produto.getNome()
                        + ": sem regra na matriz tributária quando o pedido de venda foi feito.", "/matriz-tributaria"));
            }
        }
        return lista;
    }

    /** O que a venda para outro estado vai destacar, antes de a nota existir. */
    private void revisarDestino(Venda venda, Cliente cliente, boolean retirada, List<Pendencia> lista) {
        ItensDaVenda itens = itensDaVenda(venda, tributos(venda.getId()), cliente, emitente(), retirada,
                Boolean.TRUE.equals(repository.buscarConfiguracao().difal()));
        itens.avisos().forEach(aviso -> lista.add(new Pendencia(false, aviso, null)));
        List<DadosNota.Destino> destinos = itens.linhas().stream()
                .map(DadosNota.Linha::interestadual).filter(Objects::nonNull)
                .map(DadosNota.Interestadual::destino).filter(Objects::nonNull).toList();
        if (!destinos.isEmpty()) {
            BigDecimal difal = destinos.stream().map(DadosNota.Destino::valorDifal)
                    .reduce(Dinheiro.ZERO, BigDecimal::add);
            BigDecimal fcp = destinos.stream().map(DadosNota.Destino::valorFcp)
                    .reduce(Dinheiro.ZERO, BigDecimal::add);
            lista.add(new Pendencia(false, "A recolher para " + cliente.getUf() + ": DIFAL R$ "
                    + difal.toPlainString().replace('.', ',') + " e FCP R$ " + fcp.toPlainString().replace('.', ',')
                    + " (GNRE na saída). Confira as alíquotas.", "/configuracoes"));
        }
    }

    // ----- comum

    private NotaFiscal emitir(NotaFiscal.Configuracao config, Emitente emitente, DadosNota.Operacao operacao,
                              DadosNota.Destinatario destinatario, List<DadosNota.Linha> linhas,
                              Transporte transporte, List<DadosNfce.Pagamento> pagamentos, List<String> avisos,
                              String tipo, Integer vendaId, Integer devolucaoId, Integer devolucaoFornecedorId,
                              String parceiro, int funcionarioId) {
        int numero = repository.reservarNumero();
        while (repository.inutilizado(55, config.serie(), numero)) {
            numero = repository.reservarNumero();
        }
        DadosNota dados = new DadosNota(operacao, emitente, endereco(), config.serie(), numero,
                sorteio.nextInt(100_000_000), OffsetDateTime.now(ZoneId.of("America/Sao_Paulo")), destinatario,
                linhas, transporte, pagamentos);
        MontadorNfce.Montada montada = MontadorNfce.montar(dados);
        AutorizadorNfce.Autorizacao autorizacao = autorizador.autorizar(
                AssinadorNfce.assinar(montada.documento(), certificado.chaves()));
        List<String> todos = new ArrayList<>(avisos);
        todos.addAll(montada.avisos());
        BigDecimal valor = new BigDecimal(XmlUtil.texto(
                XmlUtil.ler(autorizacao.xml()).getDocumentElement(), "vNF"));
        repository.inserir(new NotaFiscal(0, tipo, vendaId, devolucaoId, devolucaoFornecedorId, config.serie(),
                numero, montada.chave(), autorizacao.protocolo(), TextoUtil.limitar(parceiro, 150), valor, null, null,
                todos, autorizacao.xml(), List.of()), funcionarioId);
        List<DadosNota.Destino> destinos = linhas.stream().map(DadosNota.Linha::interestadual)
                .filter(Objects::nonNull).map(DadosNota.Interestadual::destino).filter(Objects::nonNull).toList();
        if (!destinos.isEmpty()) {
            // Na devolucao o destinatario e o remetente da nota: o estado continua sendo o do cliente.
            repository.gravarDestino(montada.chave(), destinatario.endereco().uf(),
                    destinos.stream().map(DadosNota.Destino::valorDifal).reduce(Dinheiro.ZERO, BigDecimal::add),
                    destinos.stream().map(DadosNota.Destino::valorFcp).reduce(Dinheiro.ZERO, BigDecimal::add));
        }
        return repository.buscarPorChave(montada.chave()).map(this::comEventos).orElse(null);
    }

    private NotaFiscal.Configuracao ativa() {
        NotaFiscal.Configuracao config = repository.buscarConfiguracao();
        if (!config.ativa()) {
            throw new IllegalArgumentException("A NF-e simulada está desligada em Configurações.");
        }
        return config;
    }

    private Emitente emitente() {
        return emitenteService.buscar().orElse(NfceService.LOJA_FICTICIA);
    }

    /** O endereco e a inscricao estadual da loja sao os que as Configuracoes guardam para a NFC-e. */
    private ConfiguracaoNfce endereco() {
        return nfceRepository.buscarConfiguracao();
    }

    private Cliente cliente(Venda venda, Integer escolhido) {
        Integer id = venda.getCliente() != null ? Integer.valueOf(venda.getCliente().getId()) : escolhido;
        return id == null ? null
                : enderecoRepository.aplicar(clienteRepository.buscarPorId(id).orElse(null), venda.getEnderecoId());
    }

    private List<Produto> produtos(Venda venda) {
        return venda.getItens().stream().map(item ->
                produtoRepository.buscarPorId(item.getProduto().getId()).orElseThrow()).toList();
    }

    private Map<Integer, SimulacaoTributos.Item> tributos(int vendaId) {
        return tributosService.buscar(vendaId).itens().stream()
                .collect(Collectors.toMap(SimulacaoTributos.Item::produtoId, Function.identity(), (a, b) -> a));
    }

    private static List<String> faltando(Cliente c) {
        return faltando(c.getCpf(), c.getLogradouro(), c.getNumero(), c.getBairro(), c.getCidade(), c.getUf(),
                c.getCodigoIbge(), c.getCep());
    }

    private static List<String> faltando(Fornecedor f) {
        return faltando(f.documento(), f.logradouro(), f.numero(), f.bairro(), f.cidade(), f.uf(), f.codigoIbge(),
                f.cep());
    }

    private static List<String> faltando(String documento, String logradouro, String numero, String bairro,
                                         String cidade, String uf, String ibge, String cep) {
        List<String> lista = new ArrayList<>();
        String limpo = DocumentoUtil.limpar(documento);
        if (DocumentoUtil.tipo(limpo) == null || !DocumentoUtil.valido(limpo)) {
            lista.add("CPF ou CNPJ válido");
        }
        if (vazio(logradouro)) {
            lista.add("logradouro");
        }
        if (vazio(numero)) {
            lista.add("número");
        }
        if (vazio(bairro)) {
            lista.add("bairro");
        }
        if (vazio(cidade)) {
            lista.add("cidade");
        }
        if (vazio(uf)) {
            lista.add("UF");
        }
        if (ibge == null || !ibge.matches("\\d{7}")) {
            lista.add("código IBGE do município");
        }
        if (cep == null || !cep.replaceAll("\\D", "").matches("\\d{8}")) {
            lista.add("CEP");
        }
        return lista;
    }

    private static boolean vazio(String valor) {
        return valor == null || valor.trim().length() < 1;
    }

    private static DadosNota.Destinatario destinatario(Cliente c) {
        String ie = soNumeros(c.getInscricaoEstadual());
        int indicador = c.getIndicadorIe() == null ? 9 : c.getIndicadorIe();
        // Contribuinte sem inscricao no cadastro sai como nao contribuinte, para a nota nao ser recusada.
        if (indicador == 1 && ie == null) {
            indicador = 9;
        }
        return new DadosNota.Destinatario(DocumentoUtil.limpar(c.getCpf()), c.getNome(),
                new DadosNota.Endereco(c.getLogradouro(), c.getNumero(), c.getComplemento(), c.getBairro(),
                        c.getCodigoIbge(), c.getCidade(), c.getUf(), c.getCep().replaceAll("\\D", "")),
                indicador, indicador == 1 ? ie : null);
    }

    private static DadosNota.Destinatario aPropriaLoja(Emitente emitente, ConfiguracaoNfce endereco) {
        String ie = soNumeros(endereco.inscricaoEstadual());
        return new DadosNota.Destinatario(DocumentoUtil.limpar(emitente.cnpj()), emitente.razaoSocial(),
                new DadosNota.Endereco(endereco.logradouro(), endereco.numero(), null, endereco.bairro(),
                        emitente.codigoIbge(), endereco.municipio(), emitente.uf(), endereco.cep()),
                ie == null ? 9 : 1, ie);
    }

    private static String soNumeros(String ie) {
        return ie != null && ie.matches("\\d{2,14}") ? ie : null;
    }

    private static int indicadorIe(String ie) {
        return soNumeros(ie) != null ? 1 : "ISENTO".equals(ie) ? 2 : 9;
    }

    private static Transporte transporte(NotaFiscal.Emissao pedido) {
        Transporte t = pedido == null ? null : pedido.transporte();
        if (t == null) {
            return Transporte.SEM_TRANSPORTE;
        }
        if (t.modalidade() < 0 || (t.modalidade() > 4 && t.modalidade() != 9)) {
            throw new IllegalArgumentException("Modalidade de frete inválida.");
        }
        String documento = DocumentoUtil.limpar(t.documento());
        if (!documento.isEmpty() && !DocumentoUtil.valido(documento)) {
            throw new IllegalArgumentException("CPF ou CNPJ da transportadora inválido.");
        }
        String placa = t.placa() == null ? "" : t.placa().replaceAll("[\\s-]", "").toUpperCase();
        if (!placa.isEmpty() && !placa.matches("[A-Z]{3}[0-9][A-Z0-9][0-9]{2}")) {
            throw new IllegalArgumentException("Placa inválida.");
        }
        if ((t.volumes() != null && (t.volumes() < 0 || t.volumes() > 999_999))
                || negativo(t.pesoLiquido()) || negativo(t.pesoBruto())) {
            throw new IllegalArgumentException("Volumes e pesos não podem ser negativos.");
        }
        return new Transporte(t.modalidade(), TextoUtil.limitar(t.transportadora(), 60),
                documento.isEmpty() ? null : documento, soNumeros(t.inscricaoEstadual()),
                TextoUtil.limitar(t.endereco(), 60), TextoUtil.limitar(t.municipio(), 60),
                TextoUtil.limitar(t.uf(), 2), placa.isEmpty() ? null : placa, TextoUtil.limitar(t.ufPlaca(), 2),
                t.volumes(), TextoUtil.limitar(t.especie(), 60), t.pesoLiquido(), t.pesoBruto());
    }

    private static boolean negativo(BigDecimal valor) {
        return valor != null && (valor.signum() < 0 || valor.precision() - valor.scale() > 12);
    }

    private static List<DadosNfce.Pagamento> semPagamento() {
        return List.of(new DadosNfce.Pagamento("90", "Sem pagamento", Dinheiro.ZERO, false));
    }

    private static int indice(Venda venda, int produtoId) {
        for (int i = 0; i < venda.getItens().size(); i++) {
            if (venda.getItens().get(i).getProduto().getId() == produtoId) {
                return i;
            }
        }
        throw new IllegalArgumentException("Item devolvido que não está no pedido de venda.");
    }

    private static ResultadoImposto proporcional(ResultadoImposto t, BigDecimal q, BigDecimal total) {
        Function<BigDecimal, BigDecimal> p = v -> v == null ? null : RateioVendaService.parte(v, q, total);
        return new ResultadoImposto(p.apply(t.baseCalculo()), t.aliqCbs(), t.aliqIbsUf(), t.aliqIbsMun(), t.aliqIs(),
                p.apply(t.valorCbs()), p.apply(t.valorIbsUf()), p.apply(t.valorIbsMun()), p.apply(t.valorIs()),
                p.apply(t.valorIcms()), p.apply(t.valorIpi()), p.apply(t.totalTributos()), p.apply(t.valorIcmsSt()),
                p.apply(t.valorSomado()), t.somados());
    }

    /** O CFOP de venda dentro do estado passa ao de fora dele. */
    static String cfopInterestadual(String cfop, boolean contribuinte) {
        String codigo = cfop == null ? "5102" : cfop.replaceAll("\\D", "");
        return switch (codigo) {
            case "5101" -> contribuinte ? "6101" : "6107";
            case "5102" -> contribuinte ? "6102" : "6108";
            case "5405" -> "6404";
            default -> codigo.startsWith("5") ? "6" + codigo.substring(1) : codigo;
        };
    }

    /** O CFOP da entrada que desfaz o da venda. */
    static String cfopDeDevolucao(String cfop, boolean interestadual) {
        String codigo = cfop == null ? "" : cfop.replaceAll("\\D", "");
        String fim = codigo.length() == 4 ? codigo.substring(1) : "";
        String devolucao = switch (fim) {
            case "101", "107" -> "201";
            case "401", "403", "404", "405", "656" -> "411";
            default -> "202";
        };
        return (interestadual ? "2" : "1") + devolucao;
    }

    private static String numeroDaVenda(int id) {
        return "%06d".formatted(id);
    }
}
