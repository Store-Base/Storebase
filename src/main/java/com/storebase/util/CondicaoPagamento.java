package com.storebase.util;

import java.math.BigDecimal;

/** Regras de juros e desconto, iguais na venda e no orcamento. A forma e as parcelas ficam no FormaPagamentoService. */
public final class CondicaoPagamento {

    private CondicaoPagamento() {}

    public static void validarJuros(BigDecimal taxaJuros) {
        if (taxaJuros.signum() < 0) {
            throw new IllegalArgumentException("A taxa de juros não pode ser negativa.");
        }
    }

    public static void validarDesconto(BigDecimal desconto, BigDecimal somaItens) {
        if (desconto.signum() < 0) {
            throw new IllegalArgumentException("O desconto não pode ser negativo.");
        }
        if (desconto.compareTo(somaItens) > 0) {
            throw new IllegalArgumentException("O desconto não pode ser maior que o total dos itens.");
        }
    }
}
