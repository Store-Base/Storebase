package com.storebase.model;

/**
 * Ao salvar, o que vier nulo fica como estava.
 *
 * @param descontoPorItem verdadeiro: o desconto vai em cada item; falso: no total da venda
 * @param regimeCaixa     verdadeiro: a loja abre e fecha o caixa, e as telas dele aparecem
 * @param transferenciaEmpresas verdadeiro: da para mandar estoque desta empresa para outra
 */
public record ConfiguracaoVenda(Boolean descontoPorItem, Boolean regimeCaixa, Boolean transferenciaEmpresas) {

    public ConfiguracaoVenda(Boolean descontoPorItem, Boolean regimeCaixa) {
        this(descontoPorItem, regimeCaixa, null);
    }
}
