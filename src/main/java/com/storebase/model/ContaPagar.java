package com.storebase.model;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Uma parcela que a loja deve, lancada a mao ou pela entrada por nota. */
public record ContaPagar(int id, Integer fornecedorId, String fornecedor, Integer entradaId, String descricao,
                         int parcela, int parcelas, BigDecimal valor, BigDecimal valorPago, LocalDate emissao,
                         LocalDate vencimento, boolean cancelada) {

    @JsonProperty
    public BigDecimal saldo() {
        return cancelada ? BigDecimal.ZERO.setScale(2) : valor.subtract(valorPago);
    }

    public record Nova(Integer fornecedorId, String descricao, BigDecimal valor, Integer parcelas,
                       LocalDate primeiroVencimento, Integer intervaloDias) {
    }

    /** Vencimento e valor de uma parcela, como na duplicata da nota. */
    public record Parcela(LocalDate vencimento, BigDecimal valor) {
    }
}
