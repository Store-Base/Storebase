package com.storebase.service;

import java.math.BigDecimal;
import com.storebase.model.Cliente;
import com.storebase.model.Funcionario;
import com.storebase.model.ItemOrcamento;
import com.storebase.model.ItemVenda;
import com.storebase.model.Orcamento;
import com.storebase.model.Produto;
import com.storebase.model.Venda;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.repository.OrcamentoRepository;
import com.storebase.repository.OrcamentoVersaoRepository;
import com.storebase.model.OrcamentoVersao;
import com.storebase.util.CondicaoPagamento;
import com.storebase.util.Dinheiro;
import com.storebase.util.DocumentoUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class OrcamentoService {

    private static final String CONVERTIDO = "convertido";
    private static final String PERDIDO = "perdido";
    private static final String SEM_DOCUMENTO = "N/A"; // a coluna cpf_cnpj nao aceita nulo

    @Autowired
    private AuditoriaService auditoria;

    @Autowired
    private LixeiraService lixeira;

    @Autowired
    private OrcamentoRepository orcamentoRepository;

    @Autowired
    private ProdutoService produtoService;

    @Autowired
    private VendaService vendaService;

    @Autowired
    private DescontoService descontoService;

    @Autowired
    private TributosVendaService tributosService;

    @Autowired
    private FormaPagamentoService formaPagamentoService;

    @Autowired
    private RecursosVendaService recursosService;

    @Autowired
    private OrcamentoVersaoRepository versaoRepository;

    @Transactional
    public void criar(Orcamento orcamento) {
        orcamento.setCpfCnpj(prepararDocumento(orcamento.getCpfCnpj(), SEM_DOCUMENTO));
        Orcamento padrao = new Orcamento();
        padrao.setValidadeDias(7);
        padrao.setDesconto(Dinheiro.ZERO);
        padrao.setFormaPagamento("PIX");
        padrao.setParcelas(1);
        padrao.setTaxaJuros(Dinheiro.ZERO);
        prepararCondicoes(orcamento, padrao);
        int id = orcamentoRepository.inserirOrcamento(orcamento);
        orcamento.setId(id);
        for (ItemOrcamento item : orcamento.getItens()) {
            orcamentoRepository.inserirItem(id, item);
        }
    }

    @Transactional
    public void atualizar(Orcamento orcamento) {
        orcamentoRepository.travar(orcamento.getId());
        Orcamento existente = buscarPorId(orcamento.getId());
        if (CONVERTIDO.equals(existente.getStatus())) {
            throw new IllegalArgumentException("Orçamento já convertido em venda não pode ser alterado.");
        }
        conferirNaoPerdido(existente);
        // O documento gravado e do cliente anterior: trocou o cliente, ele nao serve mais.
        boolean mesmoCliente = orcamento.getClienteId() == existente.getClienteId();
        orcamento.setCpfCnpj(prepararDocumento(orcamento.getCpfCnpj(),
                mesmoCliente ? existente.getCpfCnpj() : SEM_DOCUMENTO));
        if (orcamentoRepository.temProducaoGrafica(existente.getId()) &&
                !GraficaService.assinatura(existente).equals(GraficaService.assinatura(orcamento)))
            throw new IllegalArgumentException("O cliente e as quantidades estão bloqueados pela produção gráfica.");
        // Quem chama a API pode nao enviar validade, desconto nem pagamento: vale o que ja estava gravado.
        prepararCondicoes(orcamento, existente);
        orcamentoRepository.atualizarOrcamento(orcamento);
        orcamentoRepository.removerItens(orcamento.getId());
        for (ItemOrcamento item : orcamento.getItens()) {
            orcamentoRepository.inserirItem(orcamento.getId(), item);
        }
        registrarVersao(existente);
    }

    /** Se o conteudo mudou, o anterior vira uma versao e a aprovacao deixa de valer. */
    private void registrarVersao(Orcamento antes) {
        if (!recursosService.buscar().versoesOrcamento()) {
            return;
        }
        if (!conteudo(antes).equals(conteudo(buscarPorId(antes.getId())))) {
            versaoRepository.guardar(antes);
            versaoRepository.numerar(antes.getId(), antes.getVersao() + 1, null);
        }
    }

    private static String conteudo(Orcamento o) {
        String itens = o.getItens().stream()
                .map(i -> i.getProduto().getId() + ":" + i.getQuantidade() + ":" + i.getPrecoUnitario() + ":"
                        + i.getDescontoUnitario())
                .sorted().collect(Collectors.joining(";"));
        return String.join("|", String.valueOf(o.getValidadeDias()), String.valueOf(o.getDesconto()),
                o.getFormaPagamento(), String.valueOf(o.getParcelas()), String.valueOf(o.getTaxaJuros()),
                String.valueOf(o.getValorTotal()), itens);
    }

    public List<OrcamentoVersao> versoes(int orcamentoId) {
        buscarPorId(orcamentoId);
        return versaoRepository.listar(orcamentoId);
    }

    /**
     * A versao que o cliente aprovou passa a valer, e e dela que sai o pedido de venda. Aprovar uma antiga traz o
     * conteudo dela de volta numa versao nova, sem apagar a que estava valendo.
     */
    @Transactional
    public Orcamento aprovarVersao(int orcamentoId, int numero) {
        orcamentoRepository.travar(orcamentoId);
        RecursosVendaService.exigir(recursosService.buscar().versoesOrcamento(), "Versões do orçamento");
        Orcamento atual = buscarPorId(orcamentoId);
        if (CONVERTIDO.equals(atual.getStatus())) {
            throw new IllegalArgumentException("Orçamento já convertido em venda não pode ser alterado.");
        }
        conferirNaoPerdido(atual);
        if (numero == atual.getVersao()) {
            versaoRepository.numerar(orcamentoId, numero, numero);
            return buscarPorId(orcamentoId);
        }
        if (orcamentoRepository.temProducaoGrafica(orcamentoId))
            throw new IllegalArgumentException("Não restaure uma versão antiga após iniciar a produção gráfica.");
        OrcamentoVersao antiga = versaoRepository.listar(orcamentoId).stream()
                .filter(v -> v.numero() == numero).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Versão não encontrada."));
        versaoRepository.guardar(atual);
        orcamentoRepository.removerItens(orcamentoId);
        for (OrcamentoVersao.Item item : antiga.itens()) {
            Produto produto = new Produto();
            produto.setId(item.produtoId());
            ItemOrcamento novo = new ItemOrcamento(orcamentoId, produto, item.quantidade(), item.precoUnitario());
            novo.setDescontoUnitario(item.descontoUnitario());
            orcamentoRepository.inserirItem(orcamentoId, novo);
        }
        atual.setValidadeDias(antiga.validadeDias());
        atual.setDesconto(antiga.desconto());
        atual.setFormaPagamento(antiga.formaPagamento());
        atual.setParcelas(antiga.parcelas());
        atual.setTaxaJuros(antiga.taxaJuros());
        atual.setImpostosSomados(antiga.impostosSomados());
        atual.setValorTotal(antiga.valorTotal());
        orcamentoRepository.atualizarOrcamento(atual);
        versaoRepository.numerar(orcamentoId, atual.getVersao() + 1, atual.getVersao() + 1);
        return buscarPorId(orcamentoId);
    }

    /** Completa o que nao foi informado, confere as regras e calcula o total. */
    private void prepararCondicoes(Orcamento orcamento, Orcamento padrao) {
        if (orcamento.getValidadeDias() == null) orcamento.setValidadeDias(padrao.getValidadeDias());
        // Com o desconto por item, o total sai da soma deles, e nao do que estava gravado.
        if (orcamento.getDesconto() == null) {
            orcamento.setDesconto(descontoService.buscarConfiguracao().descontoPorItem() ? Dinheiro.ZERO : padrao.getDesconto());
        }
        if (orcamento.getFormaPagamento() == null) orcamento.setFormaPagamento(padrao.getFormaPagamento());
        if (orcamento.getParcelas() == null) orcamento.setParcelas(padrao.getParcelas());
        if (orcamento.getTaxaJuros() == null) orcamento.setTaxaJuros(padrao.getTaxaJuros());

        // O banco guarda 2 casas: arredondar antes mantem o total igual ao da venda convertida.
        orcamento.setDesconto(Dinheiro.arredondar(orcamento.getDesconto()));
        orcamento.setTaxaJuros(Dinheiro.arredondar(orcamento.getTaxaJuros()));
        for (ItemOrcamento item : orcamento.getItens()) {
            if (item.getQuantidade().signum() <= 0) {
                throw new IllegalArgumentException("A quantidade de cada item deve ser maior que zero.");
            }
            item.setPrecoUnitario(Dinheiro.arredondar(item.getPrecoUnitario()));
            if (item.getPrecoUnitario().signum() < 0) {
                throw new IllegalArgumentException("O preço do item não pode ser negativo.");
            }
            item.setDescontoUnitario(Dinheiro.arredondar(item.getDescontoUnitario()));
            item.calcularSubtotal();
        }

        if (orcamento.getValidadeDias() <= 0) {
            throw new IllegalArgumentException("A validade deve ser de pelo menos 1 dia.");
        }
        // Editar o orcamento mantem a forma e as parcelas combinadas, mesmo que a forma tenha mudado depois.
        boolean mesmoPagamento = padrao.getId() > 0
                && orcamento.getFormaPagamento().equals(padrao.getFormaPagamento())
                && orcamento.getParcelas().equals(padrao.getParcelas());
        if (!mesmoPagamento) {
            formaPagamentoService.validar(orcamento.getFormaPagamento(), orcamento.getParcelas());
        }
        CondicaoPagamento.validarJuros(orcamento.getTaxaJuros());
        orcamento.setDesconto(descontoService.conferir(orcamento.getDesconto(), itensDoDesconto(orcamento)));
        CondicaoPagamento.validarDesconto(orcamento.getDesconto(), orcamento.somarItens());
        orcamento.setImpostosSomados(estimarImpostos(orcamento));
        orcamento.calcularTotal();
    }

    /** O que falta no cadastro nao impede o orcamento: os impostos sao calculados de novo na venda. */
    private BigDecimal estimarImpostos(Orcamento orcamento) {
        return orcamento.getItens().isEmpty() ? Dinheiro.ZERO : tributosService.estimar(orcamento);
    }

    /** O item que chega na requisicao so traz o id do produto. Sem desconto, o nome e a categoria nao fazem falta. */
    private List<DescontoService.Item> itensDoDesconto(Orcamento orcamento) {
        boolean temDesconto = orcamento.getDesconto().signum() > 0
                || orcamento.getItens().stream().anyMatch(item -> item.getDescontoUnitario().signum() != 0);
        return orcamento.getItens().stream().map(item -> {
            Produto produto = item.getProduto();
            if (temDesconto && produto.getNome() == null) {
                produto = produtoService.buscarPorId(produto.getId());
            }
            return new DescontoService.Item(produto.getNome(), produto.getCategoria(), item.getQuantidade(),
                    item.getPrecoUnitario(), item.getDescontoUnitario());
        }).toList();
    }

    /** Documento opcional: sem ele vale o padrao; informado, precisa ser um CPF ou CNPJ valido. */
    private static String prepararDocumento(String documento, String padrao) {
        if (documento == null || documento.isBlank() || SEM_DOCUMENTO.equals(documento)) {
            return padrao;
        }
        if (!DocumentoUtil.valido(documento)) {
            throw new IllegalArgumentException("CPF ou CNPJ do orçamento inválido.");
        }
        return DocumentoUtil.limpar(documento);
    }

    @Transactional
    public void deletar(int id) {
        orcamentoRepository.travar(id);
        buscarPorId(id);
        if (orcamentoRepository.temPedidoGrafica(id))
            throw new IllegalArgumentException("Este orçamento pertence ao histórico de um pedido gráfico.");
        if (orcamentoRepository.temObraConstrucao(id))
            throw new IllegalArgumentException("Este orçamento pertence ao histórico de uma obra.");
        if (orcamentoRepository.temEncomendaPadaria(id))
            throw new IllegalArgumentException("Este orçamento pertence ao histórico de uma encomenda de padaria.");
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.ORCAMENTO, id);
        lixeira.guardar(Entidade.ORCAMENTO, id);
        orcamentoRepository.removerItens(id);
        orcamentoRepository.removerOrcamento(id);
        auditoria.registrar(antes);
    }

    private static void conferirNaoPerdido(Orcamento orcamento) {
        if (PERDIDO.equals(orcamento.getStatus())) {
            throw new IllegalArgumentException("Este orçamento está marcado como não fechado. Reabra antes de continuar.");
        }
    }

    public Orcamento buscarPorId(int id) {
        return orcamentoRepository.buscarPorId(id)
                .orElseThrow(() -> new IllegalArgumentException("Orcamento nao encontrado com id: " + id));
    }

    public List<Orcamento> listarTodos() {
        return orcamentoRepository.listarTodos();
    }

    @Transactional
    public void adicionarItem(int orcamentoId, ItemOrcamento item) {
        orcamentoRepository.travar(orcamentoId);
        if (orcamentoRepository.temProducaoGrafica(orcamentoId))
            throw new IllegalArgumentException("Edite apenas as condições comerciais do orçamento após iniciar a produção gráfica.");
        Orcamento existente = buscarPorId(orcamentoId);
        conferirNaoPerdido(existente);
        BigDecimal descontoNoTotal = descontoNoTotal(existente);
        Produto produto = produtoService.buscarAtivoPorId(item.getProduto().getId());

        item.setOrcamentoId(orcamentoId);
        item.setProduto(produto);
        item.setPrecoUnitario(produto.getPrecoVigente());
        item.setDescontoUnitario(Dinheiro.arredondar(item.getDescontoUnitario()));
        if (item.getDescontoUnitario().signum() != 0 && !descontoService.buscarConfiguracao().descontoPorItem()) {
            throw new IllegalArgumentException("O desconto da loja é no total do pedido de venda, e não por item.");
        }
        item.calcularSubtotal();

        orcamentoRepository.adicionarItem(orcamentoId, item);
        atualizarTotal(orcamentoId, descontoNoTotal);
        registrarVersao(existente);
    }

    /** Desfaz a remocao se o desconto passar do que sobrou. */
    @Transactional
    public void removerItem(int orcamentoId, int produtoId) {
        orcamentoRepository.travar(orcamentoId);
        if (orcamentoRepository.temProducaoGrafica(orcamentoId))
            throw new IllegalArgumentException("Edite apenas as condições comerciais do orçamento após iniciar a produção gráfica.");
        Orcamento existente = buscarPorId(orcamentoId);
        conferirNaoPerdido(existente);
        BigDecimal descontoNoTotal = descontoNoTotal(existente);
        orcamentoRepository.removerItem(orcamentoId, produtoId);
        atualizarTotal(orcamentoId, descontoNoTotal);
        registrarVersao(existente);
    }

    /** Parte do desconto que nao esta em nenhum item. */
    private BigDecimal descontoNoTotal(Orcamento orcamento) {
        return Dinheiro.arredondar(orcamento.getDesconto().subtract(DescontoService.somar(itensDoDesconto(orcamento))));
    }

    /** O desconto do item sai ou entra junto com ele; o dado no total continua o mesmo. */
    private void atualizarTotal(int orcamentoId, BigDecimal descontoNoTotal) {
        Orcamento orcamento = buscarPorId(orcamentoId);
        List<DescontoService.Item> itens = itensDoDesconto(orcamento);
        descontoService.conferirLimites(descontoNoTotal, itens);
        orcamento.setDesconto(Dinheiro.arredondar(descontoNoTotal.add(DescontoService.somar(itens))));
        orcamento.setImpostosSomados(estimarImpostos(orcamento));
        orcamento.calcularTotal();
        orcamentoRepository.atualizarTotais(orcamentoId, orcamento.getDesconto(), orcamento.getImpostosSomados(),
                orcamento.getValorTotal());
    }

    /**
     * @param entrega define o destino dos tributos da venda, como em VendaService.registrarVenda
     * @param credito parte do total paga com o credito do cliente
     * @param impostosConferidos como em VendaService.registrarVenda
     */
    @Transactional
    public Venda converterEmVenda(int orcamentoId, boolean entrega, BigDecimal credito, BigDecimal impostosConferidos) {
        orcamentoRepository.travar(orcamentoId);
        Orcamento orcamento = buscarPorId(orcamentoId);

        if (CONVERTIDO.equals(orcamento.getStatus())) {
            throw new IllegalArgumentException("Orcamento " + orcamentoId + " ja foi convertido em venda.");
        }
        conferirNaoPerdido(orcamento);
        if (orcamento.isVencido()) {
            throw new IllegalArgumentException("Orçamento vencido em "
                    + LocalDate.parse(orcamento.getVenceEm()).format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))
                    + ". Aumente a validade para converter em venda.");
        }
        if (orcamento.getClienteId() <= 0) {
            throw new IllegalArgumentException("Orcamento sem cliente vinculado nao pode ser convertido em venda.");
        }
        if (orcamento.getItens().isEmpty()) {
            throw new IllegalArgumentException("Orcamento sem itens nao pode ser convertido em venda.");
        }

        Cliente cliente = new Cliente();
        cliente.setId(orcamento.getClienteId());

        Funcionario funcionario = new Funcionario();
        funcionario.setId(orcamento.getUsuarioId());

        Venda venda = new Venda(cliente, funcionario);
        venda.setDesconto(orcamento.getDesconto());
        venda.setFormaPagamento(orcamento.getFormaPagamento());
        venda.setParcelas(orcamento.getParcelas());
        venda.setTaxaJuros(orcamento.getTaxaJuros());
        venda.setCreditoUsado(credito);

        for (ItemOrcamento itemOrc : orcamento.getItens()) {
            // usa o preco do orcamento para honrar o valor acordado
            Produto produtoStub = new Produto();
            produtoStub.setId(itemOrc.getProduto().getId());
            produtoStub.setPrecoVenda(itemOrc.getPrecoUnitario());
            ItemVenda item = new ItemVenda(produtoStub, itemOrc.getQuantidade());
            item.setDescontoUnitario(itemOrc.getDescontoUnitario());
            venda.getItens().add(item);
        }

        vendaService.registrarVendaDeOrcamento(venda, entrega, impostosConferidos);
        orcamentoRepository.atualizarStatus(orcamentoId, CONVERTIDO);
        orcamentoRepository.ligarVenda(orcamentoId, venda.getId());

        return venda;
    }
}
