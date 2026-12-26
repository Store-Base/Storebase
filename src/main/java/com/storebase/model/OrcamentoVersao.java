package com.storebase.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** O orcamento como era antes de uma mudanca. */
public record OrcamentoVersao(int numero, LocalDateTime substituidaEm, int validadeDias, BigDecimal desconto,
                              String formaPagamento, int parcelas, BigDecimal taxaJuros, BigDecimal impostosSomados,
                              BigDecimal valorTotal, List<Item> itens) {

    public record Item(int produtoId, String nome, BigDecimal quantidade, BigDecimal precoUnitario,
                       BigDecimal descontoUnitario) {
    }
}
