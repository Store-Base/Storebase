package com.storebase.model;

import java.math.BigDecimal;

/**
 * Item pronto para o calculo dos tributos.
 *
 * @param valor                 quantidade vezes preco, menos a parte do item no desconto da venda
 * @param incideImpostoSeletivo sem isso, o IS da regra e ignorado
 */
public record ItemCalculo(BigDecimal quantidade, BigDecimal valor, boolean incideImpostoSeletivo) {
}
