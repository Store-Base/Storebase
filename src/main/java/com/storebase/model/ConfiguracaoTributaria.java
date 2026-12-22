package com.storebase.model;

/**
 * Liga ou desliga a Reforma Tributaria na venda.
 *
 * @param reformaAtiva nulo so quando o campo nao veio na requisicao
 */
public record ConfiguracaoTributaria(Boolean reformaAtiva) {
}
