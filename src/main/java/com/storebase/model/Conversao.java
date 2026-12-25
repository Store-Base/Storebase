package com.storebase.model;

import java.math.BigDecimal;

/**
 * 1 unidade de compra vale "fator" unidades do estoque.
 *
 * @param fornecedorId nulo vale para qualquer fornecedor
 */
public record Conversao(String unidade, BigDecimal fator, Integer fornecedorId, String fornecedor) {
}
