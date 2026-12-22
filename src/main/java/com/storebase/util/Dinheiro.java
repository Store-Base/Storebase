package com.storebase.util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.NumberFormat;
import java.util.Locale;

/** Contas de dinheiro em BigDecimal, com 2 casas e arredondamento para cima no meio (HALF_UP). */
public final class Dinheiro {

    private Dinheiro() {}

    public static double arredondar(double valor) {
        return decimal(valor).doubleValue();
    }

    /** Para mensagens: R$ 1.234,56. */
    public static String formatar(double valor) {
        return NumberFormat.getCurrencyInstance(new Locale("pt", "BR")).format(valor).replace('\u00a0', ' ');
    }

    /**
     * Total a pagar, igual na venda e no orcamento: soma dos itens menos o desconto, mais
     * juros simples por parcela. Pagamento a vista nao tem juros.
     */
    public static double total(double somaItens, double desconto, int parcelas, double taxaJuros) {
        BigDecimal base = decimal(somaItens).subtract(decimal(desconto));
        if (parcelas <= 1 || taxaJuros <= 0) {
            return base.doubleValue();
        }
        BigDecimal juros = base.multiply(BigDecimal.valueOf(taxaJuros))
                .multiply(BigDecimal.valueOf(parcelas))
                .movePointLeft(2);
        return base.add(juros).setScale(2, RoundingMode.HALF_UP).doubleValue();
    }

    private static BigDecimal decimal(double valor) {
        return BigDecimal.valueOf(valor).setScale(2, RoundingMode.HALF_UP);
    }
}
