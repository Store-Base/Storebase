package com.storebase.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Entradas e saidas de um produto no periodo. O saldo inicial mais as entradas menos as saidas da o saldo final.
 *
 * @param historicoDesde quando comecou o historico deste produto; nulo sem nenhuma movimentacao
 */
public record Kardex(int produtoId, String produto, String codigo, LocalDateTime historicoDesde, BigDecimal saldoInicial,
                     BigDecimal entradas, BigDecimal saidas, BigDecimal saldoFinal, List<Movimento> movimentos) {

    /**
     * @param quantidade positiva na entrada e negativa na saida
     * @param saldo      estoque depois do movimento
     * @param documento  numero da nota do fornecedor
     * @param funcionario nulo quando foi o proprio sistema
     */
    public record Movimento(long id, LocalDateTime data, OrigemEstoque.Tipo tipo, BigDecimal quantidade, BigDecimal saldo,
                            BigDecimal custoUnitario, Integer vendaId, Integer devolucaoId, Integer entradaId,
                            String documento, String funcionario, String motivo) {
    }

    /** Uma linha do relatorio de movimentacao: o resumo do kardex de cada produto. */
    public record Resumo(int produtoId, String produto, String codigo, String categoria, BigDecimal saldoInicial,
                         BigDecimal entradas, BigDecimal saidas, BigDecimal saldoFinal) {
    }
}
