package com.storebase.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.storebase.util.Dinheiro;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Varias contas de um cliente cobradas juntas, com um vencimento so. */
public record Fatura(int id, int clienteId, String cliente, String documento, LocalDate emissao, LocalDate vencimento,
                     String observacao, boolean cancelada, List<ContaReceber> contas) {

    @JsonProperty
    public BigDecimal valor() {
        return Dinheiro.somar(contas, ContaReceber::valor);
    }

    @JsonProperty
    public BigDecimal saldo() {
        return cancelada ? Dinheiro.ZERO : Dinheiro.somar(contas, ContaReceber::saldo);
    }

    /** @param contas nulo junta todas as contas em aberto do cliente que ainda nao estao em fatura */
    public record Pedido(Integer clienteId, List<Integer> contas, LocalDate vencimento, String observacao) {
    }

    /** Uma fatura para cada cliente com conta vencendo ate a data. */
    public record Lote(LocalDate ate, LocalDate vencimento) {
    }
}
