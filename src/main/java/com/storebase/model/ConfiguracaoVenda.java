package com.storebase.model;

/** @param descontoPorItem verdadeiro: o desconto vai em cada item; falso: no total da venda */
public record ConfiguracaoVenda(Boolean descontoPorItem) {
}
