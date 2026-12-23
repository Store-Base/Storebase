package com.storebase.model;

/**
 * Ao salvar, o que vier nulo fica como estava.
 *
 * @param descontoPorItem verdadeiro: o desconto vai em cada item; falso: no total da venda
 * @param regimeCaixa     verdadeiro: a loja abre e fecha o caixa, e as telas dele aparecem
 */
public record ConfiguracaoVenda(Boolean descontoPorItem, Boolean regimeCaixa) {
}
