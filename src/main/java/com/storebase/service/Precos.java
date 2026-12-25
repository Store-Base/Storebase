package com.storebase.service;

import java.math.BigDecimal;
import java.math.RoundingMode;

final class Precos {

    private Precos() {}

    /**
     * O preco que mantem a margem atual (sobre o preco de venda) com o custo novo. Nulo quando o custo nao mudou ou
     * nao ha margem para manter: sem custo anterior, ou custo igual ou maior que o preco.
     */
    static BigDecimal mantendoMargem(BigDecimal preco, BigDecimal custoAtual, BigDecimal custoNovo) {
        if (custoAtual.signum() <= 0 || custoNovo.signum() <= 0 || custoNovo.compareTo(custoAtual) == 0
                || custoAtual.compareTo(preco) >= 0) {
            return null;
        }
        return custoNovo.multiply(preco).divide(custoAtual, 2, RoundingMode.HALF_UP);
    }
}
