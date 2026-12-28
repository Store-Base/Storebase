package com.storebase.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Dinheiro adiantado, pelo cliente ou ao fornecedor. */
public final class Adiantamento {

    private Adiantamento() {}

    /** @param valor sempre positivo */
    public record Pedido(BigDecimal valor, String formaPagamento) {
    }

    /** @param devolvivel o que ainda pode voltar em dinheiro: o adiantado e nao usado */
    public record Saldo(int id, String nome, BigDecimal saldo, BigDecimal devolvivel) {
    }

    /** @param valor negativo quando o saldo foi devolvido */
    public record Lancamento(LocalDateTime data, int id, String nome, BigDecimal valor, String formaPagamento,
                             String funcionario) {
    }

    public record Situacao(java.util.List<Saldo> saldos, java.util.List<Lancamento> lancamentos) {
    }
}
