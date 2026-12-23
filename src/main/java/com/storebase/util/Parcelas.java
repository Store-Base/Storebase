package com.storebase.util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/** Divisao de um valor em parcelas. */
public final class Parcelas {

    public static final int MAXIMO = 48;

    private Parcelas() {}

    /** Parcelas iguais ao centavo; a ultima leva a sobra, para a soma fechar no total. */
    public static List<BigDecimal> dividir(BigDecimal total, int quantidade) {
        BigDecimal parcela = total.divide(BigDecimal.valueOf(quantidade), 2, RoundingMode.DOWN);
        List<BigDecimal> parcelas = new ArrayList<>();
        for (int i = 1; i < quantidade; i++) {
            parcelas.add(parcela);
        }
        parcelas.add(Dinheiro.arredondar(total.subtract(parcela.multiply(BigDecimal.valueOf(quantidade - 1L)))));
        return parcelas;
    }
}
