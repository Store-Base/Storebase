package com.storebase.model;

import java.math.BigDecimal;

/**
 * Categoria de produto.
 *
 * @param limiteDesconto maior desconto permitido, em %. Nulo: sem limite; zero: nenhum desconto
 * @param produtos       quantos produtos usam a categoria, contando os inativos. Ignorado na gravacao
 */
public record Categoria(Integer id, String nome, BigDecimal limiteDesconto, int produtos) {
}
