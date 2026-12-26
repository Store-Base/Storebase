package com.storebase.util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.text.NumberFormat;
import java.util.Collection;
import java.util.Locale;
import java.util.function.Function;

/** Contas de dinheiro e de percentuais em BigDecimal, com 2 casas e arredondamento para cima no meio (HALF_UP). */
public final class Dinheiro {

    public static final BigDecimal ZERO = new BigDecimal("0.00");

    /** Um numero como 1e999999999 cabe em poucos bytes do pedido e esgota a memoria ao ser arredondado. */
    private static final int DIGITOS_INTEIROS = 15;
    private static final int CASAS = 30;

    private Dinheiro() {}

    /** Para os campos que comecam em zero: nulo vira zero, e um numero absurdo e recusado. */
    public static BigDecimal aceitar(BigDecimal valor) {
        if (valor == null) {
            return ZERO;
        }
        if (valor.precision() - (long) valor.scale() > DIGITOS_INTEIROS || valor.scale() > CASAS) {
            throw new IllegalArgumentException("Valor fora do limite.");
        }
        return valor;
    }

    /** Nulo vale zero. */
    public static BigDecimal arredondar(BigDecimal valor) {
        return aceitar(valor).setScale(2, RoundingMode.HALF_UP);
    }

    /** O numero lido de um pedido em JSON, sem passar por double na conta. Nulo continua nulo. */
    public static BigDecimal ler(Object numero) {
        return numero == null ? null : aceitar(new BigDecimal(((Number) numero).toString()));
    }

    /** Coluna sem valor vale zero. Sempre com ao menos 2 casas, mesmo na soma vazia, que o banco devolve como 0. */
    public static BigDecimal ler(ResultSet rs, String coluna) throws SQLException {
        BigDecimal valor = rs.getBigDecimal(coluna);
        if (valor == null) {
            return ZERO;
        }
        return valor.scale() < 2 ? valor.setScale(2) : valor;
    }

    public static BigDecimal vezes(BigDecimal valor, int quantidade) {
        return valor.multiply(BigDecimal.valueOf(quantidade));
    }

    /** Preco vezes uma quantidade com fracao, ja em centavos. */
    public static BigDecimal vezes(BigDecimal valor, BigDecimal quantidade) {
        return valor.multiply(quantidade).setScale(2, RoundingMode.HALF_UP);
    }

    public static BigDecimal dividir(BigDecimal valor, BigDecimal partes) {
        return valor.divide(partes, 2, RoundingMode.HALF_UP);
    }

    public static BigDecimal dividir(BigDecimal valor, int partes) {
        return valor.divide(BigDecimal.valueOf(partes), 2, RoundingMode.HALF_UP);
    }

    public static <T> BigDecimal somar(Collection<T> itens, Function<? super T, BigDecimal> campo) {
        return arredondar(itens.stream().map(campo).reduce(ZERO, BigDecimal::add));
    }

    /** Quanto a parte representa do total, de 0 a 100. Sem total, zero. */
    public static BigDecimal percentual(BigDecimal parte, BigDecimal total) {
        return total.signum() > 0 ? parte.movePointRight(2).divide(total, 2, RoundingMode.HALF_UP) : ZERO;
    }

    /** Para mensagens: R$ 1.234,56. */
    public static String formatar(BigDecimal valor) {
        return NumberFormat.getCurrencyInstance(new Locale("pt", "BR")).format(valor).replace('\u00a0', ' ');
    }

    /**
     * Total a pagar, igual na venda e no orcamento: soma dos itens menos o desconto, mais
     * juros simples por parcela. Pagamento a vista nao tem juros.
     */
    public static BigDecimal total(BigDecimal somaItens, BigDecimal desconto, int parcelas, BigDecimal taxaJuros) {
        BigDecimal base = arredondar(somaItens).subtract(arredondar(desconto));
        if (parcelas <= 1 || taxaJuros == null || taxaJuros.signum() <= 0) {
            return base;
        }
        BigDecimal juros = vezes(base.multiply(taxaJuros), parcelas).movePointLeft(2);
        return base.add(juros).setScale(2, RoundingMode.HALF_UP);
    }
}
