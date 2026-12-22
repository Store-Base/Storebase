package com.storebase.model;

import java.time.LocalDate;

/**
 * Liga ou desliga o calculo dos impostos na venda.
 *
 * @param reformaAtiva nulo so quando o campo nao veio na requisicao
 * @param inicioCobranca primeiro dia em que IBS, CBS e IS somam ao total. Nulo mantem o que esta gravado
 */
public record ConfiguracaoTributaria(Boolean reformaAtiva, LocalDate inicioCobranca) {
}
