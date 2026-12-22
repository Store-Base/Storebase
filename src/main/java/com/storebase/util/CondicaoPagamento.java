package com.storebase.util;

import java.util.Set;

/** Regras de pagamento e desconto, iguais na venda e no orcamento. */
public final class CondicaoPagamento {

    private static final Set<String> FORMAS =
            Set.of("PIX", "DINHEIRO", "CARTAO_CREDITO", "CARTAO_DEBITO", "BOLETO");
    private static final Set<String> FORMAS_PARCELADAS = Set.of("CARTAO_CREDITO", "BOLETO");
    private static final int MAXIMO_PARCELAS = 12;

    private CondicaoPagamento() {}

    public static void validar(String formaPagamento, int parcelas, double taxaJuros) {
        if (formaPagamento == null || !FORMAS.contains(formaPagamento)) {
            throw new IllegalArgumentException("Forma de pagamento inválida.");
        }
        if (parcelas < 1 || parcelas > MAXIMO_PARCELAS) {
            throw new IllegalArgumentException("O número de parcelas deve ficar entre 1 e " + MAXIMO_PARCELAS + ".");
        }
        if (parcelas > 1 && !FORMAS_PARCELADAS.contains(formaPagamento)) {
            throw new IllegalArgumentException("Só cartão de crédito e boleto podem ser parcelados.");
        }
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
