package com.storebase.service;

import com.storebase.util.Quantidade;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.math.BigDecimal;
import com.storebase.model.Autorizacao;
import com.storebase.model.Comprovante;
import com.storebase.model.ContaReceber;
import com.storebase.model.FormaPagamento;
import com.storebase.model.ItemVenda;
import com.storebase.model.OrigemEstoque;
import com.storebase.model.PrecoPago;
import com.storebase.model.Produto;
import com.storebase.model.SimulacaoTributos;
import com.storebase.model.TributosVenda;
import com.storebase.model.Venda;
import com.storebase.repository.ClienteEnderecoRepository;
import com.storebase.repository.DevolucaoRepository;
import com.storebase.repository.NfceRepository;
import com.storebase.repository.ProdutoRepository;
import com.storebase.repository.VendaRepository;
import com.storebase.util.CondicaoPagamento;
import com.storebase.util.Dinheiro;
import com.storebase.util.TextoUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.List;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;

@Service
public class VendaService {

    @Autowired
    private com.storebase.repository.ReservaRepository reservaRepository;

    @Autowired
    private VendaRepository vendaRepository;

    @Autowired
    private ProdutoRepository produtoRepository;

    @Autowired
    private ClienteEnderecoRepository enderecoRepository;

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
    private MaquininhaService maquininhaService;

    @Autowired
    private NfceRepository nfceRepository;

    @Autowired
    private EventoFiscalService eventoFiscalService;

    @Autowired
    private ContaReceberService contaReceberService;

    @Autowired
    private VendaEsperaService vendaEsperaService;

    @Autowired
    private AutorizacaoService autorizacaoService;

    @Autowired
    private PlanoContaService planoService;

    @Autowired
    private BloqueioService bloqueioService;

    @Autowired
    private IndicacaoService indicacaoService;

    @Autowired
    private VendaRepetidaService repetidaService;

    @Autowired
    private RetiradaService retiradaService;

    /**
     * Venda comum: vale o preco cadastrado, e nao o que vier na requisicao.
     *
     * @param entrega define o destino dos tributos: verdadeiro, o municipio do cliente; falso, o da loja
     * @param impostosConferidos o que a tela mostrou como somado ao total. A venda e recusada se mudou; nulo nao confere
     */
    @Transactional
    public void registrarVenda(Venda venda, boolean entrega, BigDecimal impostosConferidos) {
        registrar(venda, false, false, entrega, impostosConferidos, null);
    }

    /** A venda retomada sai da lista das nao finalizadas na mesma transacao, para nao ser faturada duas vezes. */
    @Transactional
    public void registrarVenda(Venda venda, boolean entrega, BigDecimal impostosConferidos, Integer esperaId) {
        registrarVenda(venda, entrega, impostosConferidos, esperaId, null);
    }

    /** @param autorizacaoId a senha do gerente para o desconto acima do limite; nula, o limite vale */
    @Transactional
    public void registrarVenda(Venda venda, boolean entrega, BigDecimal impostosConferidos, Integer esperaId,
                               Integer autorizacaoId) {
        if (esperaId != null) {
            vendaEsperaService.concluir(esperaId);
        }
        registrar(venda, false, false, entrega, impostosConferidos, autorizacaoId);
    }

    /**
     * Venda convertida de orcamento: vale o combinado, com o preco que vem no produto de cada item. O desconto
     * e o pagamento foram conferidos ao gravar o orcamento, e mudar a configuracao depois nao desfaz o acordo.
     */
    @Transactional
    public void registrarVendaDeOrcamento(Venda venda, boolean entrega, BigDecimal impostosConferidos) {
        registrar(venda, true, true, entrega, impostosConferidos, null);
    }

    /** Preços vêm exclusivamente da comanda persistida; as demais regras são as da venda comum. */
    @Transactional
    public void registrarVendaDeComanda(Venda venda, BigDecimal impostosConferidos) {
        registrar(venda, false, true, false, impostosConferidos, null);
    }

    private void registrar(Venda venda, boolean deOrcamento, boolean precoCombinado, boolean entrega, BigDecimal impostosConferidos,
                           Integer autorizacaoId) {
        if (venda.getItens() == null || venda.getItens().isEmpty()) {
            throw new IllegalArgumentException("O pedido de venda deve conter ao menos um item.");
        }

        // O banco guarda 2 casas: arredondar antes mantem o total igual ao gravado.
        venda.setDesconto(Dinheiro.arredondar(venda.getDesconto()));
        venda.setTaxaJuros(Dinheiro.arredondar(venda.getTaxaJuros()));
        CondicaoPagamento.validarJuros(venda.getTaxaJuros());

        // Busca os produtos reais no banco antes de validar
        for (ItemVenda item : venda.getItens()) {
            if (item.getQuantidade().signum() <= 0) {
                throw new IllegalArgumentException(
                        "Quantidade deve ser maior que zero para o produto: " + item.getProduto().getId());
            }
            Produto produtoDoBanco = produtoRepository.buscarPorId(item.getProduto().getId())
                    .orElseThrow(() -> new IllegalArgumentException(
                            "Produto não encontrado com id: " + item.getProduto().getId()));
            if (!produtoDoBanco.isAtivo()) {
                throw new IllegalArgumentException("Produto inativo não pode ser vendido: " + produtoDoBanco.getNome());
            }
            // O preco por horario e o de quando o item entrou no carrinho, aceito por ate 4 horas.
            LocalDateTime incluido = item.getIncluidoEm();
            if (incluido != null && incluido.isBefore(LocalDateTime.now().plusMinutes(5))
                    && incluido.isAfter(LocalDateTime.now().minusHours(4))) {
                produtoDoBanco.setPrecoHorario(produtoRepository.precoNoHorario(produtoDoBanco.getId(), incluido)
                        .orElse(null));
            }
            BigDecimal preco = precoCombinado ? item.getProduto().getPrecoVenda() : produtoDoBanco.getPrecoVigente();
            item.setProduto(produtoDoBanco);
            item.setSubtotal(Dinheiro.vezes(preco, item.getQuantidade()));
            item.setDescontoUnitario(Dinheiro.arredondar(item.getDescontoUnitario()));

            if (produtoDoBanco.getQuantidadeEstoque().compareTo(item.getQuantidade()) < 0) {
                throw new IllegalArgumentException(
                        "Estoque insuficiente para o produto: " + produtoDoBanco.getNome()
                                + ". Disponivel: " + Quantidade.formatar(produtoDoBanco.getQuantidadeEstoque())
                                + ", solicitado: " + Quantidade.formatar(item.getQuantidade()));
            }
            BigDecimal reservado = Optional.ofNullable(reservaRepository.reservado(produtoDoBanco.getId()))
                    .orElse(BigDecimal.ZERO);
            BigDecimal livre = produtoDoBanco.getQuantidadeEstoque().subtract(reservado);
            if (reservado.signum() > 0 && livre.compareTo(item.getQuantidade()) < 0) {
                throw new IllegalArgumentException(produtoDoBanco.getNome() + " tem "
                        + Quantidade.formatar(reservado) + " reservado para ordem de serviço. Disponível para vender: "
                        + Quantidade.formatar(livre.max(BigDecimal.ZERO)) + ".");
            }
        }

        venda.calcularTotal();
        BigDecimal somaItens = Dinheiro.arredondar(venda.getValorTotal());
        if (!deOrcamento) {
            venda.setDesconto(autorizacaoId == null
                    ? descontoService.conferir(venda.getDesconto(), itensDoDesconto(venda))
                    : descontoService.conferir(venda.getDesconto(), itensDoDesconto(venda), true));
        }
        CondicaoPagamento.validarDesconto(venda.getDesconto(), somaItens);

        if (venda.getEnderecoId() != null && (venda.getCliente() == null || enderecoRepository
                .buscar(venda.getCliente().getId(), venda.getEnderecoId()).isEmpty())) {
            throw new IllegalArgumentException("Endereço não encontrado para este cliente.");
        }
        // Antes de gravar, com as regras de hoje: mudar a matriz depois nao muda esta venda.
        List<SimulacaoTributos.Item> tributos = tributosService.calcular(venda, entrega);
        venda.setImpostosSomados(Dinheiro.somar(venda.getItens(), ItemVenda::getImpostosSomados));
        if (impostosConferidos != null && Dinheiro.arredondar(impostosConferidos).compareTo(venda.getImpostosSomados()) != 0) {
            throw new IllegalArgumentException("Os impostos desta venda mudaram para "
                    + Dinheiro.formatar(venda.getImpostosSomados()) + ". Confira o total e finalize de novo.");
        }
        planoService.conferirTipo(venda.getPlanoContaId());
        if (venda.getDataEntrega() != null && venda.getDataEntrega().isBefore(LocalDate.now())) {
            throw new IllegalArgumentException("A data de entrega não pode ser anterior a hoje.");
        }
        prepararPagamento(venda, Dinheiro.arredondar(somaItens.subtract(venda.getDesconto()).add(venda.getImpostosSomados())),
                deOrcamento);
        bloqueioService.conferirVenda(venda, somaItens);

        int vendaId = vendaRepository.inserirPedido(venda);
        venda.setId(vendaId);
        planoService.classificarVenda(vendaId, venda.getPlanoContaId());
        if (venda.getCreditoUsado().signum() > 0) {
            creditoService.usar(venda.getCliente().getId(), venda.getCreditoUsado(), vendaId,
                    venda.getFuncionario().getId());
        }

        for (ItemVenda item : venda.getItens()) {
            vendaRepository.inserirItem(vendaId, item);

            int linhasAfetadas = produtoRepository.movimentarEstoque(item.getProduto().getId(), item.getQuantidade().negate(),
                    OrigemEstoque.venda(vendaId));
            if (linhasAfetadas == 0) {
                throw new IllegalArgumentException(
                        "Estoque insuficiente para o produto: " + item.getProduto().getNome()
                                + " (alterado por outra venda ao mesmo tempo).");
            }
        }
        venda.getPagamentos().forEach(parte -> vendaRepository.inserirPagamento(vendaId, parte));
        if (autorizacaoId != null) {
            autorizacaoService.usar(autorizacaoId, Autorizacao.Acao.DESCONTO, venda.getFuncionario().getId(),
                    venda.getDesconto(), venda.getItens().stream()
                            .map(item -> new Autorizacao.Item(item.getProduto().getId(), item.getQuantidade(),
                                    item.getDescontoUnitario()))
                            .toList(), null, vendaId);
        }
        tributosService.gravar(vendaId, tributos);
        faturar(venda);
        maquininhaService.gravarEscolhas(vendaId, venda.getCartoes());
        caixaService.registrarVenda(venda);
        if (venda.getRepeticaoId() != null) {
            repetidaService.registrada(venda.getRepeticaoId(), venda.getRepeticaoData(), vendaId,
                    venda.getCliente() == null ? null : venda.getCliente().getId());
        }
        if (venda.isRetiradaPosterior() || venda.getDataEntrega() != null) {
            retiradaService.marcar(vendaId, venda.getFuncionario().getId());
        }
        if (venda.getCliente() != null) {
            indicacaoService.reavaliar(vendaId, venda.getFuncionario().getId());
        }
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
        if (!venda.getPagamentos().isEmpty()) {
            // Cada forma vira uma conta ja quitada, para a baixa dizer como o dinheiro entrou.
            venda.getPagamentos().forEach(parte -> contaReceberService.faturarPaga(venda.getId(), clienteId,
                    parte.valor(), 1, parte.formaPagamento(), formaPagamentoService.nome(parte.formaPagamento()),
                    funcionarioId));
            return;
        }
        if (venda.getSinal() != null) {
            String formaSinal = venda.getSinal().formaPagamento();
            contaReceberService.faturarPaga(venda.getId(), clienteId, venda.getSinal().valor(), 1, formaSinal,
                    "sinal em " + formaPagamentoService.nome(formaSinal), funcionarioId);
            contaReceberService.gerarRestante(venda.getId(), clienteId, valor.subtract(venda.getSinal().valor()),
                    venda.getDataEntrega() == null ? LocalDate.now() : venda.getDataEntrega(), funcionarioId);
            return;
        }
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
            throw new IllegalArgumentException("O crédito usado não pode passar do valor do pedido de venda.");
        }
        if (venda.getSinal() != null) {
            prepararSinal(venda, Dinheiro.arredondar(aPagar.subtract(credito)));
        }
        if (venda.getPagamentos().size() == 1) {
            venda.setFormaPagamento(venda.getPagamentos().get(0).formaPagamento());
            venda.setPagamentos(null);
        }
        if (!venda.getPagamentos().isEmpty()) {
            dividirPagamento(venda, Dinheiro.arredondar(aPagar.subtract(credito)));
        } else if (credito.signum() > 0 && credito.compareTo(aPagar) == 0) {
            venda.setFormaPagamento(FormaPagamento.CREDITO_DO_CLIENTE.codigo());
            venda.setParcelas(1);
            venda.setTaxaJuros(Dinheiro.ZERO);
        } else if (!deOrcamento && venda.getSinal() == null) {
            formaPagamentoService.validar(venda.getFormaPagamento(), venda.getParcelas());
        }
        if (venda.getCliente() == null && formaPagamentoService.buscarAPrazo(venda.getFormaPagamento()).isPresent()) {
            throw new IllegalArgumentException("Escolha o cliente para vender a prazo.");
        }
        venda.setValorTotal(Dinheiro.arredondar(credito.add(
                Dinheiro.total(aPagar, credito, venda.getParcelas(), venda.getTaxaJuros()))));
        conferirRecebido(venda);
    }

    /** O sinal entra agora, numa forma a vista; o restante fica a receber, sem parcelas nem juros. */
    private void prepararSinal(Venda venda, BigDecimal aPagar) {
        String forma = venda.getSinal().formaPagamento();
        BigDecimal valor = Dinheiro.arredondar(venda.getSinal().valor());
        if (venda.getCliente() == null) {
            throw new IllegalArgumentException("Escolha o cliente para receber um sinal.");
        }
        formaPagamentoService.validar(forma, 1);
        if (formaPagamentoService.buscarAPrazo(forma).isPresent()) {
            throw new IllegalArgumentException("O sinal precisa ser pago na hora, não a prazo.");
        }
        if (valor.signum() <= 0 || valor.compareTo(aPagar) >= 0) {
            throw new IllegalArgumentException("O sinal deve ser maior que zero e menor que "
                    + Dinheiro.formatar(aPagar) + ".");
        }
        venda.setSinal(new Venda.Pagamento(forma, valor));
        venda.setPagamentos(null);
        venda.setFormaPagamento(FormaPagamento.SINAL.codigo());
        venda.setParcelas(1);
        venda.setTaxaJuros(Dinheiro.ZERO);
    }

    /** Em mais de uma forma, a venda e a vista: cada parte entra na hora, sem parcelas nem juros. */
    private void dividirPagamento(Venda venda, BigDecimal aDividir) {
        Set<String> formas = new HashSet<>();
        List<Venda.Pagamento> partes = new ArrayList<>();
        for (Venda.Pagamento parte : venda.getPagamentos()) {
            formaPagamentoService.validar(parte.formaPagamento(), 1);
            if (formaPagamentoService.buscarAPrazo(parte.formaPagamento()).isPresent()) {
                throw new IllegalArgumentException("Venda a prazo não pode ser dividida com outra forma.");
            }
            if (!formas.add(parte.formaPagamento())) {
                throw new IllegalArgumentException("Cada forma de pagamento entra uma vez só.");
            }
            BigDecimal valor = Dinheiro.arredondar(parte.valor());
            if (valor.signum() <= 0) {
                throw new IllegalArgumentException("Informe o valor de cada forma de pagamento.");
            }
            partes.add(new Venda.Pagamento(parte.formaPagamento(), valor));
        }
        BigDecimal soma = Dinheiro.somar(partes, Venda.Pagamento::valor);
        if (soma.compareTo(aDividir) != 0) {
            throw new IllegalArgumentException("As formas de pagamento somam " + Dinheiro.formatar(soma)
                    + ", e o pedido de venda é de " + Dinheiro.formatar(aDividir) + ".");
        }
        venda.setPagamentos(partes);
        venda.setFormaPagamento(FormaPagamento.VARIAS);
        venda.setParcelas(1);
        venda.setTaxaJuros(Dinheiro.ZERO);
    }

    private void conferirRecebido(Venda venda) {
        if (venda.getValorRecebido() == null) {
            return;
        }
        BigDecimal emDinheiro = venda.getValorEmDinheiro();
        if (emDinheiro.signum() == 0) {
            venda.setValorRecebido(null);
        } else if (venda.getValorRecebido().compareTo(emDinheiro) < 0) {
            throw new IllegalArgumentException("O valor recebido é menor que a parte em dinheiro, de "
                    + Dinheiro.formatar(emDinheiro) + ".");
        }
    }

    /**
     * Desfaz a venda inteira: os itens voltam ao estoque e o credito usado volta ao cliente. A venda continua
     * gravada, com quem cancelou e por que.
     *
     * @param forma como o dinheiro voltou, para o caixa; nula, vale a forma da venda
     */
    @Transactional
    public Venda cancelar(int id, String motivo, String forma, int funcionarioId, Integer autorizacaoId,
                          boolean administrador) {
        if (!administrador) {
            if (autorizacaoId == null
                    || !autorizacaoService.buscarConfiguracao().pede(Autorizacao.Acao.CANCELAR_VENDA)) {
                throw new AccessDeniedException("Só o administrador cancela vendas.");
            }
            autorizacaoService.usar(autorizacaoId, Autorizacao.Acao.CANCELAR_VENDA, funcionarioId, null, null, id, id);
        }
        return cancelar(id, motivo, forma, funcionarioId);
    }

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
            throw new IllegalArgumentException("Este pedido de venda já foi cancelado.");
        }
        if (venda.getItens().stream().anyMatch(item -> item.getQuantidadeDevolvida().signum() > 0)) {
            throw new IllegalArgumentException("Este pedido de venda já tem devolução e não pode ser cancelado. "
                    + "Devolva o restante dos itens.");
        }
        bloqueioService.conferirCancelamento(id, venda.getValorTotal(), funcionarioId);
        vendaRepository.cancelar(id, funcionarioId, texto);
        for (ItemVenda item : venda.getItens()) {
            produtoRepository.movimentarEstoque(item.getProduto().getId(), item.getQuantidade(),
                    OrigemEstoque.cancelamento(id, texto));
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
        eventoFiscalService.cancelarDaVenda(id, motivo, funcionarioId);
        nfceRepository.cancelarDaVenda(id);
        indicacaoService.reavaliar(id, funcionarioId);
        return buscarPorId(id);
    }

    private static List<DescontoService.Item> itensDoDesconto(Venda venda) {
        return venda.getItens().stream().map(item -> new DescontoService.Item(item.getProduto().getNome(),
                item.getProduto().getCategoria(), item.getQuantidade(), item.getPrecoUnitario(),
                item.getDescontoUnitario())).toList();
    }

    public Venda buscarPorId(int id) {
        return vendaRepository.buscarPorId(id)
                .orElseThrow(() -> new IllegalArgumentException("Pedido de venda nao encontrado com id: " + id));
    }

    public TributosVenda buscarTributos(int id) {
        buscarPorId(id);
        return tributosService.buscar(id);
    }

    public List<Venda> listarTodas() {
        return vendaRepository.listarTodas();
    }

    public List<PrecoPago> precosPagos(int clienteId, List<Integer> produtos) {
        if (produtos.isEmpty()) {
            return List.of();
        }
        return vendaRepository.precosPagos(clienteId, produtos.stream().distinct().limit(200).toList());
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
