package com.storebase.model;

import java.math.BigDecimal;

/**
 * Receita e tributos gravados das vendas de um periodo.
 *
 * @param receitaLiquida    itens de todas as vendas do periodo, menos o desconto e sem os juros
 * @param receitaComTributo a parte da receita liquida que tem tributo gravado
 * @param totalReforma      CBS, IBS e IS
 * @param totalLegado       ICMS e IPI, so informativos
 */
public record PainelTributos(BigDecimal receitaLiquida, BigDecimal receitaComTributo,
                             BigDecimal valorCbs, BigDecimal valorIbsUf, BigDecimal valorIbsMun, BigDecimal valorIs,
                             BigDecimal valorIcms, BigDecimal valorIpi,
                             BigDecimal totalReforma, BigDecimal totalLegado) {
}
