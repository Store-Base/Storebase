package com.storebase.service;

import com.storebase.model.Loja;
import com.storebase.model.Produto;
import com.storebase.model.Transferencia;
import com.storebase.repository.ProdutoRepository;
import com.storebase.repository.TransferenciaRepository;
import com.storebase.util.TextoUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;

/** Mercadoria de uma loja para outra. O total da empresa nao muda. */
@Service
public class TransferenciaService {

    @Autowired
    private TransferenciaRepository transferenciaRepository;

    @Autowired
    private ProdutoRepository produtoRepository;

    @Autowired
    private ProdutoService produtoService;

    @Autowired
    private LojaService lojaService;

    public List<Transferencia> listar() {
        return transferenciaRepository.listar();
    }

    public List<Transferencia.NaLoja> estoquePorLoja(int produtoId) {
        produtoService.buscarPorId(produtoId);
        return transferenciaRepository.estoquePorLoja(produtoId);
    }

    @Transactional
    public int transferir(Transferencia.Pedido pedido, int funcionarioId) {
        Loja origem = lojaService.buscarAtiva(pedido.origemId());
        Loja destino = lojaService.buscarAtiva(pedido.destinoId());
        if (origem.id() == destino.id()) {
            throw new IllegalArgumentException("A loja de destino precisa ser diferente da de origem.");
        }
        List<Transferencia.ItemPedido> itens = pedido.itens() == null ? List.of() : pedido.itens();
        if (itens.isEmpty()) {
            throw new IllegalArgumentException("Adicione ao menos um produto.");
        }
        if (itens.stream().anyMatch(item -> item.produtoId() == null || item.quantidade() == null
                || item.quantidade() <= 0)) {
            throw new IllegalArgumentException("Informe o produto e uma quantidade maior que zero em cada item.");
        }
        if (itens.stream().map(Transferencia.ItemPedido::produtoId).distinct().count() != itens.size()) {
            throw new IllegalArgumentException("Cada produto entra uma vez só na transferência.");
        }
        int id = transferenciaRepository.inserir(origem.id(), destino.id(), funcionarioId,
                TextoUtil.limitar(pedido.observacao(), 255));
        // Sempre na mesma ordem: duas transferencias ao mesmo tempo nao travam uma a outra.
        for (Transferencia.ItemPedido item : itens.stream()
                .sorted(Comparator.comparing(Transferencia.ItemPedido::produtoId)).toList()) {
            Produto produto = produtoService.buscarAtivoPorId(item.produtoId());
            if (!produtoRepository.transferirEstoque(produto.getId(), item.quantidade(), origem.id(), destino.id(), id)) {
                throw new IllegalArgumentException("Estoque insuficiente de " + produto.getNome() + " em "
                        + origem.nome() + ".");
            }
            transferenciaRepository.inserirItem(id, produto.getId(), item.quantidade());
        }
        return id;
    }
}
