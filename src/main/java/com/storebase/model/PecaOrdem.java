package com.storebase.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** As pecas da ordem contra o estoque, e o que foi pedido ao fornecedor por causa dela. */
public record PecaOrdem(List<Situacao> pecas, List<Pedido> pedidos) {

    /**
     * @param reservado quanto esta separado para esta ordem
     * @param aCaminho  pedido ao fornecedor e ainda nao chegou
     * @param falta     o que ainda precisa ser pedido
     */
    public record Situacao(int produtoId, String nome, BigDecimal precisa, BigDecimal reservado, BigDecimal aCaminho,
                           BigDecimal falta) {
    }

    public record Pedido(int pedidoCompraId, String fornecedor, LocalDate previsao, String situacao) {
    }

    public record Pedir(Integer fornecedorId, LocalDate previsao) {
    }
}
