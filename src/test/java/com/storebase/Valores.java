package com.storebase;

import java.math.BigDecimal;

/** Valores em dinheiro nos testes, com as 2 casas que vem do banco. */
public final class Valores {

    private Valores() {}

    public static BigDecimal dec(String valor) {
        BigDecimal numero = new BigDecimal(valor);
        return numero.scale() < 2 ? numero.setScale(2) : numero;
    }

    public static BigDecimal dec(double valor) {
        return dec(BigDecimal.valueOf(valor).toPlainString());
    }
}
