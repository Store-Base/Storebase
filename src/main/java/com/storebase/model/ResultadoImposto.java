package com.storebase.model;

import java.math.BigDecimal;

/**
 * Tributos de um item. As aliquotas de CBS e IBS ja vem com a reducao da regra.
 *
 * @param baseCalculo base do IBS e da CBS: valor do item mais o IS
 */
public record ResultadoImposto(
        BigDecimal baseCalculo,
        BigDecimal aliqCbs,
        BigDecimal aliqIbsUf,
        BigDecimal aliqIbsMun,
        BigDecimal valorCbs,
        BigDecimal valorIbsUf,
        BigDecimal valorIbsMun,
        BigDecimal valorIs,
        BigDecimal valorIcms,
        BigDecimal valorIpi,
        BigDecimal totalTributos) {
}
