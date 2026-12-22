package com.storebase.model;

import java.math.BigDecimal;
import java.util.Set;

/**
 * Tributos de um item. As aliquotas de CBS e IBS ja vem com a reducao da regra.
 *
 * @param aliqIs      zero quando o produto nao tem IS; nao inclui o valor por unidade
 * @param baseCalculo base do IBS e da CBS: valor do item mais o IS
 * @param valorIcms   ICMS da loja, que ja esta no preco. Zero quando o CST nao tem destaque
 * @param valorIcmsSt zero quando a loja nao cobra a substituicao tributaria
 * @param valorSomado a parte dos tributos que soma ao total da venda
 */
public record ResultadoImposto(
        BigDecimal baseCalculo,
        BigDecimal aliqCbs,
        BigDecimal aliqIbsUf,
        BigDecimal aliqIbsMun,
        BigDecimal aliqIs,
        BigDecimal valorCbs,
        BigDecimal valorIbsUf,
        BigDecimal valorIbsMun,
        BigDecimal valorIs,
        BigDecimal valorIcms,
        BigDecimal valorIpi,
        BigDecimal totalTributos,
        BigDecimal valorIcmsSt,
        BigDecimal valorSomado,
        Set<Tributo> somados) {
}
