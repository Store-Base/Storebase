package com.storebase.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Entrada ou saida do credito de um cliente.
 *
 * @param valor positivo quando o cliente ganha credito e negativo quando gasta
 */
public record MovimentoCredito(int id, LocalDateTime data, Tipo tipo, BigDecimal valor, Integer vendaId,
                               Integer devolucaoId, String funcionario, String observacao) {

    /** MANUAL e o credito gerado ou retirado pelo administrador. */
    public enum Tipo { MANUAL, DEVOLUCAO, VENDA, CANCELAMENTO, INDICACAO, ADIANTAMENTO, SALDO_DEVOLVIDO }
}
