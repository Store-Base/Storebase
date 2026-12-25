package com.storebase.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Pedido de compra ao fornecedor. So vira estoque quando a nota dele da entrada. */
public record PedidoCompra(int id, int fornecedorId, String fornecedor, String documentoFornecedor,
                           LocalDateTime data, LocalDate previsao, Status status, String observacao,
                           Integer entradaId, String funcionario, BigDecimal valorTotal, List<Item> itens) {

    public enum Status { ABERTO, RECEBIDO, CANCELADO }

    public record Item(int produtoId, String nome, String codigo, int quantidade, BigDecimal custoUnitario,
                       String unidade, BigDecimal fator) {
    }

    public record Entrada(Integer fornecedorId, LocalDate previsao, String observacao, List<ItemEntrada> itens) {
    }

    public record ItemEntrada(int produtoId, int quantidade, BigDecimal custoUnitario, String unidade,
                              BigDecimal fator) {

        public ItemEntrada(int produtoId, int quantidade, BigDecimal custoUnitario) {
            this(produtoId, quantidade, custoUnitario, null, null);
        }
    }

    /**
     * Produto abaixo do estoque minimo.
     *
     * @param fornecedorId   de quem veio ou a quem foi pedido por ultimo, ou nulo
     * @param jaPedido       unidades em pedidos de compra em aberto
     */
    public record Sugestao(int produtoId, String nome, String codigo, int quantidade, int estoqueMinimo,
                           SituacaoEstoque situacao, BigDecimal custo, Integer fornecedorId, int jaPedido) {
    }
}
