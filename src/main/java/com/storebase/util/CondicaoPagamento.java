package com.storebase.util;

/** Regras de juros e desconto, iguais na venda e no orcamento. A forma e as parcelas ficam no FormaPagamentoService. */
public final class CondicaoPagamento {

    private CondicaoPagamento() {}

    public static void validarJuros(double taxaJuros) {
        if (taxaJuros < 0) {
            throw new IllegalArgumentException("A taxa de juros não pode ser negativa.");
        }
    }

    public static void validarDesconto(double desconto, double somaItens) {
        if (desconto < 0) {
            throw new IllegalArgumentException("O desconto não pode ser negativo.");
        }
        if (desconto > somaItens) {
            throw new IllegalArgumentException("O desconto não pode ser maior que o total dos itens.");
        }
    }
}
