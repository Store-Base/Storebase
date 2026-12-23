package com.storebase.model;

import java.time.LocalDateTime;
import java.util.List;

/** Mercadoria que saiu de uma loja e entrou em outra, na mesma hora. */
public record Transferencia(int id, LocalDateTime data, String origem, String destino, String funcionario,
                            String observacao, List<Item> itens) {

    public record Item(int produtoId, String produto, String codigo, int quantidade) {
    }

    public record Pedido(Integer origemId, Integer destinoId, String observacao, List<ItemPedido> itens) {
    }

    public record ItemPedido(Integer produtoId, Integer quantidade) {
    }

    /** Quanto de um produto ha em uma loja. */
    public record NaLoja(int lojaId, String loja, int quantidade) {
    }
}
