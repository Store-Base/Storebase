package com.storebase.model;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Uma parcela que o cliente deve.
 *
 * @param vendaId    a venda a prazo que gerou a conta; nulo no debito lancado a mao
 * @param faturaId   a fatura em que a conta esta, ou nulo
 * @param vencimento o da fatura, quando a conta esta numa
 * @param cancelada  debito cancelado ou venda desfeita
 */
public record ContaReceber(int id, int clienteId, String cliente, String documento, Integer vendaId, Integer faturaId,
                           String descricao, int parcela, int parcelas, BigDecimal valor, BigDecimal valorPago,
                           LocalDate emissao, LocalDate vencimento, boolean cancelada) {

    @JsonProperty
    public BigDecimal saldo() {
        return cancelada ? BigDecimal.ZERO.setScale(2) : valor.subtract(valorPago);
    }

    /** Debito lancado a mao. O debito de venda muda pela propria venda. */
    public record Debito(Integer clienteId, String descricao, BigDecimal valor, Integer parcelas,
                         LocalDate primeiroVencimento, Integer intervaloDias, Integer planoContaId,
                         String competencia) {

        /** Com o tipo automatico e o mes da emissao. */
        public Debito(Integer clienteId, String descricao, BigDecimal valor, Integer parcelas,
                      LocalDate primeiroVencimento, Integer intervaloDias) {
            this(clienteId, descricao, valor, parcelas, primeiroVencimento, intervaloDias, null, null);
        }
    }
}
