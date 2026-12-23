package com.storebase.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Entradas e saidas de um produto no periodo. O saldo inicial mais as entradas menos as saidas da o saldo final.
 *
 * @param historicoDesde quando comecou o historico deste produto; nulo sem nenhuma movimentacao
 */
public record Kardex(int produtoId, String produto, String codigo, LocalDateTime historicoDesde, int saldoInicial,
                     int entradas, int saidas, int saldoFinal, List<Movimento> movimentos) {

    /**
     * @param quantidade positiva na entrada e negativa na saida
     * @param saldo      estoque depois do movimento
     * @param documento  numero da nota do fornecedor
     * @param funcionario nulo quando foi o proprio sistema
     */
    public record Movimento(long id, LocalDateTime data, OrigemEstoque.Tipo tipo, int quantidade, int saldo,
                            BigDecimal custoUnitario, Integer vendaId, Integer devolucaoId, Integer entradaId,
                            String documento, String funcionario, String motivo, String loja) {
    }

    /** Uma linha do relatorio de movimentacao: o resumo do kardex de cada produto. */
    public record Resumo(int produtoId, String produto, String codigo, String categoria, int saldoInicial,
                         int entradas, int saidas, int saldoFinal) {
    }
}
