package com.storebase.model;

import java.math.BigDecimal;
import java.util.List;

/**
 * Venda ainda aberta, para simular os tributos.
 *
 * @param clienteId nulo na venda avulsa
 * @param entrega   verdadeiro usa o municipio do cliente como destino; falso, o da loja (D18)
 * @param desconto  em reais, sobre a venda inteira
 */
public record SimulacaoEntrada(Integer clienteId, boolean entrega, BigDecimal desconto, List<Item> itens) {

    /** @param precoUnitario nulo usa o preco cadastrado */
    public record Item(Integer produtoId, Integer quantidade, BigDecimal precoUnitario) {
    }
}
