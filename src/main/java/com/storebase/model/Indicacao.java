package com.storebase.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Quem trouxe um cliente novo.
 *
 * @param vendaId a compra do indicado que gerou o credito; nula enquanto ele nao saiu
 * @param naoEstornado o que um estorno nao conseguiu tirar, porque o credito ja tinha sido gasto
 */
public record Indicacao(int id, int indicadorId, String indicadorNome, int indicadoId, String indicadoNome,
                        LocalDateTime criadaEm, Integer vendaId, BigDecimal valor, LocalDateTime creditadaEm,
                        BigDecimal compraMinima, BigDecimal naoEstornado) {
}
