package com.storebase.model;

import com.storebase.util.Qtd;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Mercadoria que saiu de uma empresa e entrou em outra, na mesma hora, vista por uma delas.
 *
 * @param enviada verdadeiro: saiu desta empresa; falso: chegou nela
 */
public record Transferencia(int id, LocalDateTime data, boolean enviada, String outraEmpresa, String funcionario,
                            String observacao, List<Item> itens) {

    public record Item(int produtoId, String produto, String codigo, BigDecimal quantidade) {
    }

    public record Pedido(Integer destinoId, String observacao, List<ItemPedido> itens) {
    }

    /**
     * @param destinoProdutoId o produto da empresa de destino; nulo, o de mesmo codigo de barras
     * @param cadastrar        sem produto correspondente, cadastrar uma copia na empresa de destino
     */
    public record ItemPedido(Integer produtoId, @Qtd BigDecimal quantidade, Integer destinoProdutoId, boolean cadastrar) {
    }

    /** Um produto da empresa de destino. */
    public record Produto(int id, String nome, String codigo) {
    }

    /** @param destino nulo quando a outra empresa nao tem produto com o mesmo codigo de barras */
    public record Correspondencia(BigDecimal disponivel, Produto destino) {
    }
}
