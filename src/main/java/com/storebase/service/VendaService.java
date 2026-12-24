package com.storebase.service;

import java.math.BigDecimal;
import com.storebase.model.Comprovante;
import com.storebase.model.ContaReceber;
import com.storebase.model.FormaPagamento;
import com.storebase.model.ItemVenda;
import com.storebase.model.OrigemEstoque;
import com.storebase.model.Produto;
import com.storebase.model.SimulacaoTributos;
import com.storebase.model.TributosVenda;
import com.storebase.model.Venda;
import com.storebase.repository.DevolucaoRepository;
import com.storebase.repository.NfceRepository;
import com.storebase.repository.ProdutoRepository;
import com.storebase.repository.VendaRepository;
import com.storebase.util.CondicaoPagamento;
import com.storebase.util.Dinheiro;
import com.storebase.util.TextoUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class VendaService {

    @Autowired
    private VendaRepository vendaRepository;

    @Autowired
    private ProdutoRepository produtoRepository;

    @Autowired
    private TributosVendaService tributosService;

    @Autowired
    private DescontoService descontoService;

    @Autowired
    private FormaPagamentoService formaPagamentoService;

    @Autowired
    private CreditoService creditoService;

    @Autowired
    private DevolucaoRepository devolucaoRepository;

    @Autowired
    private CaixaService caixaService;

    @Autowired
    private NfceRepository nfceRepository;

    @Autowired
    private ContaReceberService contaReceberService;

    @Autowired
    private VendaEsperaService vendaEsperaService;

    /**
     * Venda comum: vale o preco cadastrado, e nao o que vier na requisicao.
     *
     * @param entrega define o destino dos tributos: verdadeiro, o municipio do cliente; falso, o da loja
     * @param impostosConferidos o que a tela mostrou como somado ao total. A venda e recusada se mudou; nulo nao confere
     */
    @Transactional
    public void registrarVenda(Venda venda, boolean entrega, BigDecimal impostosConferidos) {
        registrar(venda, false, entrega, impostosConferidos);
    }

    /** A venda retomada sai da lista das nao finalizadas na mesma transacao, para nao ser faturada duas vezes. */
    @Transactional
    public void registrarVenda(Venda venda, boolean entrega, BigDecimal impostosConferidos, Integer esperaId) {
        if (esperaId != null) {
            vendaEsperaService.concluir(esperaId);
        }
        registrar(venda, false, entrega, impostosConferidos);
    }

    /**
     * Venda convertida de orcamento: vale o combinado, com o preco que vem no produto de cada item. O desconto
     * e o pagamento foram conferidos ao gravar o orcamento, e mudar a configuracao depois nao desfaz o acordo.
     */
    @Transactional
    public void registrarVendaDeOrcamento(Venda venda, boolean entrega, BigDecimal impostosConferidos) {
        registrar(venda, true, entrega, impostosConferidos);
    }

    private void registrar(Venda venda, boolean deOrcamento, boolean entrega, BigDecimal impostosConferidos) {
        if (venda.getItens() == null || venda.getItens().isEmpty()) {
            throw new IllegalArgumentException("A venda deve conter ao menos um item.");
        }

        // O banco guarda 2 casas: arredondar antes mantem o total igual ao gravado.
        venda.setDesconto(Dinheiro.arredondar(venda.getDesconto()));
        venda.setTaxaJuros(Dinheiro.arredondar(venda.getTaxaJuros()));
        CondicaoPagamento.validarJuros(venda.getTaxaJuros());

        // Busca os produtos reais no banco antes de validar
        for (ItemVenda item : venda.getItens()) {
            if (item.getQuantidade() <= 0) {
                throw new IllegalArgumentException(
                        "Quantidade deve ser maior que zero para o produto: " + item.getProduto().getId());
            }
            Produto produtoDoBanco = produtoRepository.buscarPorId(item.getProduto().getId())
                    .orElseThrow(() -> new IllegalArgumentException(
                            "Produto não encontrado com id: " + item.getProduto().getId()));
            if (!produtoDoBanco.isAtivo()) {
                throw new IllegalArgumentException("Produto inativo não pode ser vendido: " + produtoDoBanco.getNome());
            }
            BigDecimal preco = deOrcamento ? item.getProduto().getPrecoVenda() : produtoDoBanco.getPrecoVigente();
            item.setProduto(produtoDoBanco);
            item.setSubtotal(Dinheiro.vezes(preco, item.getQuantidade()));
            item.setDescontoUnitario(Dinheiro.arredondar(item.getDescontoUnitario()));

            if (produtoDoBanco.getQuantidadeEstoque() < item.getQuantidade()) {
                throw new IllegalArgumentException(
                        "Estoque insuficiente para o produto: " + produtoDoBanco.getNome()
                                + ". Disponivel: " + produtoDoBanco.getQuantidadeEstoque()
                                + ", solicitado: " + item.getQuantidade());
            }
        }

        venda.calcularTotal();
        BigDecimal somaItens = Dinheiro.arredondar(venda.getValorTotal());
        if (!deOrcamento) {
            venda.setDesconto(descontoService.conferir(venda.getDesconto(), itensDoDesconto(venda)));
        }
        CondicaoPagamento.validarDesconto(venda.getDesconto(), somaItens);

        // Antes de gravar, com as regras de hoje: mudar a matriz depois nao muda esta venda.
        List<SimulacaoTributos.Item> tributos = tributosService.calcular(venda, entrega);
        venda.setImpostosSomados(Dinheiro.somar(venda.getItens(), ItemVenda::getImpostosSomados));
        if (impostosConferidos != null && Dinheiro.arredondar(impostosConferidos).compareTo(venda.getImpostosSomados()) != 0) {
            throw new IllegalArgumentException("Os impostos desta venda mudaram para "
                    + Dinheiro.formatar(venda.getImpostosSomados()) + ". Confira o total e finalize de novo.");
        }
        prepararPagamento(venda, Dinheiro.arredondar(somaItens.subtract(venda.getDesconto()).add(venda.getImpostosSomados())),
                deOrcamento);

        int vendaId = vendaRepository.inserirPedido(venda);
        venda.setId(vendaId);
        if (venda.getCreditoUsado().signum() > 0) {
            creditoService.usar(venda.getCliente().getId(), venda.getCreditoUsado(), vendaId,
                    venda.getFuncionario().getId());
        }

        for (ItemVenda item : venda.getItens()) {
            vendaRepository.inserirItem(vendaId, item);

            int linhasAfetadas = produtoRepository.movimentarEstoque(item.getProduto().getId(), -item.getQuantidade(),
                    OrigemEstoque.venda(vendaId));
            if (linhasAfetadas == 0) {
                throw new IllegalArgumentException(
                        "Estoque insuficiente para o produto: " + item.getProduto().getNome()
                                + " (alterado por outra venda ao mesmo tempo).");
            }
        }
        tributosService.gravar(vendaId, tributos);
        faturar(venda);
        caixaService.registrarVenda(venda);
    }

    /**
     * Toda venda com cliente vira conta a receber: em aberto na venda a prazo, ja quitada na paga na hora. A venda
     * avulsa nao tem de quem cobrar e fica fora.
     */
    private void faturar(Venda venda) {
        if (venda.getCliente() == null) {
            return;
        }
        BigDecimal valor = venda.getValorTotal().subtract(venda.getCreditoUsado());
        int clienteId = venda.getCliente().getId();
        int funcionarioId = venda.getFuncionario().getId();
        String forma = venda.getFormaPagamento() == null ? "DINHEIRO" : venda.getFormaPagamento();
        formaPagamentoService.buscarAPrazo(forma).ifPresentOrElse(
                aPrazo -> contaReceberService.gerarDaVenda(venda.getId(), clienteId, valor, venda.getParcelas(),
                        aPrazo, funcionarioId),
                () -> contaReceberService.faturarPaga(venda.getId(), clienteId, valor, venda.getParcelas(),
                        forma, formaPagamentoService.nome(forma),
                        funcionarioId));
    }

    /** O credito abate antes dos juros, que so correm sobre o que falta pagar. */
    private void prepararPagamento(Venda venda, BigDecimal aPagar, boolean deOrcamento) {
        BigDecimal credito = Dinheiro.arredondar(venda.getCreditoUsado());
        venda.setCreditoUsado(credito);
        if (credito.signum() < 0) {
            throw new IllegalArgumentException("O crédito usado não pode ser negativo.");
        }
        if (credito.signum() > 0 && venda.getCliente() == null) {
            throw new IllegalArgumentException("Escolha o cliente para usar o crédito dele.");
        }
        if (credito.compareTo(aPagar) > 0) {
            throw new IllegalArgumentException("O crédito usado não pode passar do valor da venda.");
        }
        if (credito.signum() > 0 && credito.compareTo(aPagar) == 0) {
            venda.setFormaPagamento(FormaPagamento.CREDITO_DO_CLIENTE.codigo());
            venda.setParcelas(1);
            venda.setTaxaJuros(Dinheiro.ZERO);
        } else if (!deOrcamento) {
            formaPagamentoService.validar(venda.getFormaPagamento(), venda.getParcelas());
        }
        if (venda.getCliente() == null && formaPagamentoService.buscarAPrazo(venda.getFormaPagamento()).isPresent()) {
            throw new IllegalArgumentException("Escolha o cliente para vender a prazo.");
        }
        venda.setValorTotal(Dinheiro.arredondar(credito.add(
                Dinheiro.total(aPagar, credito, venda.getParcelas(), venda.getTaxaJuros()))));
    }

    /**
     * Desfaz a venda inteira: os itens voltam ao estoque e o credito usado volta ao cliente. A venda continua
     * gravada, com quem cancelou e por que.
     *
     * @param forma como o dinheiro voltou, para o caixa; nula, vale a forma da venda
     */
    @Transactional
    public Venda cancelar(int id, String motivo, String forma, int funcionarioId) {
        String texto = TextoUtil.limitar(motivo, 255);
        if (texto == null) {
            throw new IllegalArgumentException("Informe o motivo do cancelamento.");
        }
        // Travada antes de ler: outro cancelamento ou uma devolucao ao mesmo tempo espera este terminar.
        devolucaoRepository.travarVenda(id);
        Venda venda = buscarPorId(id);
        if (venda.isCancelada()) {
            throw new IllegalArgumentException("Esta venda já foi cancelada.");
        }
        if (venda.getItens().stream().anyMatch(item -> item.getQuantidadeDevolvida() > 0)) {
            throw new IllegalArgumentException("Esta venda já tem devolução e não pode ser cancelada. "
                    + "Devolva o restante dos itens.");
        }
        vendaRepository.cancelar(id, funcionarioId, texto);
        for (ItemVenda item : venda.getItens()) {
            produtoRepository.movimentarEstoque(item.getProduto().getId(), item.getQuantidade(),
                    OrigemEstoque.cancelamento(id, texto, venda.getLojaId()));
        }
        if (venda.getCreditoUsado().signum() > 0) {
            creditoService.estornar(venda.getCliente().getId(), venda.getCreditoUsado(), id, funcionarioId);
        }
        // Na venda a prazo, volta so o que ja tinha sido recebido, e o resto deixa de ser cobrado.
        List<ContaReceber> contas = contaReceberService.listarDaVenda(id);
        BigDecimal aDevolver = contas.isEmpty() ? venda.getValorTotal().subtract(venda.getCreditoUsado())
                : contaReceberService.cancelarDaVenda(contas);
        caixaService.registrarEstorno(venda, forma, aDevolver, null, funcionarioId, texto);
        // A NFC-e simulada acompanha a venda.
        nfceRepository.cancelarDaVenda(id);
        return buscarPorId(id);
    }

    private static List<DescontoService.Item> itensDoDesconto(Venda venda) {
        return venda.getItens().stream().map(item -> new DescontoService.Item(item.getProduto().getNome(),
                item.getProduto().getCategoria(), item.getQuantidade(), item.getPrecoUnitario(),
                item.getDescontoUnitario())).toList();
    }

    public Venda buscarPorId(int id) {
        return vendaRepository.buscarPorId(id)
                .orElseThrow(() -> new IllegalArgumentException("Venda nao encontrada com id: " + id));
    }

    public TributosVenda buscarTributos(int id) {
        buscarPorId(id);
        return tributosService.buscar(id);
    }

    public List<Venda> listarTodas() {
        return vendaRepository.listarTodas();
    }

    public List<Venda> listarPorCliente(int clienteId) {
        return vendaRepository.listarPorCliente(clienteId);
    }

    public Comprovante gerarComprovante(int vendaId) {
        Venda venda = buscarPorId(vendaId);
        Comprovante comprovante = new Comprovante();
        comprovante.setNumeroVenda(venda.getId());
        comprovante.setData(venda.getData().toString());
        comprovante.setNomeCliente(venda.getClienteNome());
        comprovante.setNomeFuncionario(venda.getFuncionario().getNome());
        comprovante.setItens(venda.getItens());
        comprovante.setDesconto(venda.getDesconto());
        comprovante.setValorTotal(venda.getValorTotal());
        comprovante.setFormaPagamento(venda.getFormaPagamento());
        comprovante.setCancelada(venda.isCancelada());
        return comprovante;
    }
}
