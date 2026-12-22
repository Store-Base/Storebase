package com.storebase.service;

import com.storebase.model.Cliente;
import com.storebase.model.Funcionario;
import com.storebase.model.ItemOrcamento;
import com.storebase.model.ItemVenda;
import com.storebase.model.Orcamento;
import com.storebase.model.Produto;
import com.storebase.model.Venda;
import com.storebase.repository.OrcamentoRepository;
import com.storebase.util.Dinheiro;
import com.storebase.util.DocumentoUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Set;

@Service
public class OrcamentoService {

    private static final String CONVERTIDO = "convertido";
    private static final String SEM_DOCUMENTO = "N/A"; // a coluna cpf_cnpj nao aceita nulo
    private static final Set<String> FORMAS_PARCELADAS = Set.of("CARTAO_CREDITO", "BOLETO");
    private static final Set<String> FORMAS =
            Set.of("PIX", "DINHEIRO", "CARTAO_CREDITO", "CARTAO_DEBITO", "BOLETO");
    private static final int MAXIMO_PARCELAS = 12;

    @Autowired
    private OrcamentoRepository orcamentoRepository;

    @Autowired
    private ProdutoService produtoService;

    @Autowired
    private VendaService vendaService;

    @Transactional
    public void criar(Orcamento orcamento) {
        orcamento.setCpfCnpj(prepararDocumento(orcamento.getCpfCnpj(), SEM_DOCUMENTO));
        Orcamento padrao = new Orcamento();
        padrao.setValidadeDias(7);
        padrao.setDesconto(0.0);
        padrao.setFormaPagamento("PIX");
        padrao.setParcelas(1);
        padrao.setTaxaJuros(0.0);
        prepararCondicoes(orcamento, padrao);
        int id = orcamentoRepository.inserirOrcamento(orcamento);
        orcamento.setId(id);
        for (ItemOrcamento item : orcamento.getItens()) {
            orcamentoRepository.inserirItem(id, item);
        }
    }

    @Transactional
    public void atualizar(Orcamento orcamento) {
        Orcamento existente = buscarPorId(orcamento.getId());
        if (CONVERTIDO.equals(existente.getStatus())) {
            throw new IllegalArgumentException("Orçamento já convertido em venda não pode ser alterado.");
        }
        // O documento gravado e do cliente anterior: trocou o cliente, ele nao serve mais.
        boolean mesmoCliente = orcamento.getClienteId() == existente.getClienteId();
        orcamento.setCpfCnpj(prepararDocumento(orcamento.getCpfCnpj(),
                mesmoCliente ? existente.getCpfCnpj() : SEM_DOCUMENTO));
        // A tela antiga nao envia validade, desconto nem pagamento: vale o que ja estava gravado.
        prepararCondicoes(orcamento, existente);
        orcamentoRepository.atualizarOrcamento(orcamento);
        orcamentoRepository.removerItens(orcamento.getId());
        for (ItemOrcamento item : orcamento.getItens()) {
            orcamentoRepository.inserirItem(orcamento.getId(), item);
        }
    }

    /** Completa o que nao foi informado, confere as regras e calcula o total. */
    private static void prepararCondicoes(Orcamento orcamento, Orcamento padrao) {
        if (orcamento.getValidadeDias() == null) orcamento.setValidadeDias(padrao.getValidadeDias());
        if (orcamento.getDesconto() == null) orcamento.setDesconto(padrao.getDesconto());
        if (orcamento.getFormaPagamento() == null) orcamento.setFormaPagamento(padrao.getFormaPagamento());
        if (orcamento.getParcelas() == null) orcamento.setParcelas(padrao.getParcelas());
        if (orcamento.getTaxaJuros() == null) orcamento.setTaxaJuros(padrao.getTaxaJuros());

        // O banco guarda 2 casas: arredondar antes mantem o total igual ao da venda convertida.
        orcamento.setDesconto(Dinheiro.arredondar(orcamento.getDesconto()));
        orcamento.setTaxaJuros(Dinheiro.arredondar(orcamento.getTaxaJuros()));
        for (ItemOrcamento item : orcamento.getItens()) {
            if (item.getQuantidade() <= 0) {
                throw new IllegalArgumentException("A quantidade de cada item deve ser maior que zero.");
            }
            item.setPrecoUnitario(Dinheiro.arredondar(item.getPrecoUnitario()));
            if (item.getPrecoUnitario() < 0) {
                throw new IllegalArgumentException("O preço do item não pode ser negativo.");
            }
            item.calcularSubtotal();
        }

        if (orcamento.getValidadeDias() <= 0) {
            throw new IllegalArgumentException("A validade deve ser de pelo menos 1 dia.");
        }
        if (!FORMAS.contains(orcamento.getFormaPagamento())) {
            throw new IllegalArgumentException("Forma de pagamento inválida.");
        }
        if (orcamento.getParcelas() < 1 || orcamento.getParcelas() > MAXIMO_PARCELAS) {
            throw new IllegalArgumentException("O número de parcelas deve ficar entre 1 e " + MAXIMO_PARCELAS + ".");
        }
        if (orcamento.getParcelas() > 1 && !FORMAS_PARCELADAS.contains(orcamento.getFormaPagamento())) {
            throw new IllegalArgumentException("Só cartão de crédito e boleto podem ser parcelados.");
        }
        if (orcamento.getTaxaJuros() < 0) {
            throw new IllegalArgumentException("A taxa de juros não pode ser negativa.");
        }
        calcularTotal(orcamento);
    }

    private static void calcularTotal(Orcamento orcamento) {
        if (orcamento.getDesconto() < 0) {
            throw new IllegalArgumentException("O desconto não pode ser negativo.");
        }
        if (orcamento.getDesconto() > orcamento.somarItens()) {
            throw new IllegalArgumentException("O desconto não pode ser maior que o total dos itens.");
        }
        orcamento.calcularTotal();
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
        buscarPorId(id);
        orcamentoRepository.removerItens(id);
        orcamentoRepository.removerOrcamento(id);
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
        buscarPorId(orcamentoId);
        Produto produto = produtoService.buscarAtivoPorId(item.getProduto().getId());

        item.setOrcamentoId(orcamentoId);
        item.setProduto(produto);
        item.setPrecoUnitario(produto.getPrecoVenda());
        item.calcularSubtotal();

        orcamentoRepository.adicionarItem(orcamentoId, item);
        atualizarTotal(orcamentoId);
    }

    /** Desfaz a remocao se o desconto passar do que sobrou. */
    @Transactional
    public void removerItem(int orcamentoId, int produtoId) {
        buscarPorId(orcamentoId);
        orcamentoRepository.removerItem(orcamentoId, produtoId);
        atualizarTotal(orcamentoId);
    }

    private void atualizarTotal(int orcamentoId) {
        Orcamento orcamento = buscarPorId(orcamentoId);
        calcularTotal(orcamento);
        orcamentoRepository.atualizarValorTotal(orcamentoId, orcamento.getValorTotal());
    }

    @Transactional
    public Venda converterEmVenda(int orcamentoId) {
        Orcamento orcamento = buscarPorId(orcamentoId);

        if (CONVERTIDO.equals(orcamento.getStatus())) {
            throw new IllegalArgumentException("Orcamento " + orcamentoId + " ja foi convertido em venda.");
        }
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

        for (ItemOrcamento itemOrc : orcamento.getItens()) {
            // usa o preco do orcamento para honrar o valor acordado
            Produto produtoStub = new Produto();
            produtoStub.setId(itemOrc.getProduto().getId());
            produtoStub.setPrecoVenda(itemOrc.getPrecoUnitario());
            venda.getItens().add(new ItemVenda(produtoStub, itemOrc.getQuantidade()));
        }

        vendaService.registrarVendaDeOrcamento(venda);
        orcamentoRepository.atualizarStatus(orcamentoId, CONVERTIDO);

        return venda;
    }
}
