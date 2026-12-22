package com.storebase.service;

import com.storebase.model.Comprovante;
import com.storebase.model.ItemVenda;
import com.storebase.model.Produto;
import com.storebase.model.SimulacaoTributos;
import com.storebase.model.TributosVenda;
import com.storebase.model.Venda;
import com.storebase.repository.ProdutoRepository;
import com.storebase.repository.VendaRepository;
import com.storebase.util.CondicaoPagamento;
import com.storebase.util.Dinheiro;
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

    /**
     * Venda comum: vale o preco cadastrado, e nao o que vier na requisicao.
     *
     * @param entrega define o destino dos tributos: verdadeiro, o municipio do cliente; falso, o da loja
     */
    @Transactional
    public void registrarVenda(Venda venda, boolean entrega) {
        registrar(venda, false, entrega);
    }

    /** Venda convertida de orcamento: vale o preco combinado, que vem no produto de cada item. */
    @Transactional
    public void registrarVendaDeOrcamento(Venda venda, boolean entrega) {
        registrar(venda, true, entrega);
    }

    private void registrar(Venda venda, boolean manterPreco, boolean entrega) {
        if (venda.getItens() == null || venda.getItens().isEmpty()) {
            throw new IllegalArgumentException("A venda deve conter ao menos um item.");
        }

        // O banco guarda 2 casas: arredondar antes mantem o total igual ao gravado.
        venda.setDesconto(Dinheiro.arredondar(venda.getDesconto()));
        venda.setTaxaJuros(Dinheiro.arredondar(venda.getTaxaJuros()));
        CondicaoPagamento.validar(venda.getFormaPagamento(), venda.getParcelas(), venda.getTaxaJuros());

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
            double preco = manterPreco ? item.getProduto().getPrecoVenda() : produtoDoBanco.getPrecoVenda();
            item.setProduto(produtoDoBanco);
            item.setSubtotal(preco * item.getQuantidade());

            if (produtoDoBanco.getQuantidadeEstoque() < item.getQuantidade()) {
                throw new IllegalArgumentException(
                        "Estoque insuficiente para o produto: " + produtoDoBanco.getNome()
                                + ". Disponivel: " + produtoDoBanco.getQuantidadeEstoque()
                                + ", solicitado: " + item.getQuantidade());
            }
        }

        venda.calcularTotal();
        double somaItens = Dinheiro.arredondar(venda.getValorTotal());
        CondicaoPagamento.validarDesconto(venda.getDesconto(), somaItens);
        venda.setValorTotal(Dinheiro.total(somaItens, venda.getDesconto(),
                venda.getParcelas(), venda.getTaxaJuros()));

        // Antes de gravar, com as regras de hoje: mudar a matriz depois nao muda esta venda.
        List<SimulacaoTributos.Item> tributos = tributosService.calcular(venda, entrega);

        int vendaId = vendaRepository.inserirPedido(venda);
        venda.setId(vendaId);

        for (ItemVenda item : venda.getItens()) {
            vendaRepository.inserirItem(vendaId, item);

            int linhasAfetadas = produtoRepository.baixarEstoque(item.getProduto().getId(), item.getQuantidade());
            if (linhasAfetadas == 0) {
                throw new IllegalArgumentException(
                        "Estoque insuficiente para o produto: " + item.getProduto().getNome()
                                + " (alterado por outra venda ao mesmo tempo).");
            }
        }
        tributosService.gravar(vendaId, tributos);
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
        return comprovante;
    }
}
