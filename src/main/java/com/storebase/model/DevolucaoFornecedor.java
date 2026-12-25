package com.storebase.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Devolucao de mercadoria de uma entrada ao fornecedor.
 *
 * @param valorAbatido o que deixou de ser devido nas contas a pagar da nota
 * @param valorCredito o que virou credito com o fornecedor
 */
public record DevolucaoFornecedor(int id, int entradaId, int fornecedorId, String fornecedor, String numeroNota,
                                  LocalDateTime data, String funcionario, BigDecimal valorTotal,
                                  BigDecimal valorAbatido, BigDecimal valorCredito, String motivo,
                                  List<Item> itens) {

    public record Item(int itemEntradaId, int produtoId, String nome, String codigo, int quantidade,
                       BigDecimal valor) {
    }

    /** @param aPagar o que ainda se deve da nota: a devolucao abate isso antes de gerar credito */
    public record Disponivel(int entradaId, String numeroNota, String fornecedor, BigDecimal aPagar,
                             List<ItemDisponivel> itens) {
    }

    /** @param valorTotal o que a nota cobrou pela quantidade que entrou */
    public record ItemDisponivel(int itemEntradaId, int produtoId, String nome, String codigo, int quantidade,
                                 int quantidadeDevolvida, BigDecimal valorTotal, BigDecimal valorDevolvido,
                                 int estoque) {
    }

    public record Pedido(int entradaId, String motivo, List<ItemPedido> itens) {
    }

    public record ItemPedido(int itemEntradaId, int quantidade) {
    }

    /** Saldo de credito com um fornecedor. */
    public record Credito(int fornecedorId, String fornecedor, BigDecimal saldo) {
    }
}
