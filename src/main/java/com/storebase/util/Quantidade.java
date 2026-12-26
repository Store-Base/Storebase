package com.storebase.util;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;

/**
 * Quantidade de produto, que pode ter fracao (1,5 kg). O banco guarda NUMERIC(14,3). Aqui o valor fica sempre sem
 * zeros sobrando, para 5 continuar aparecendo como 5 e nao como 5,000. Compare com compareTo ou signum, nunca com
 * equals.
 */
public final class Quantidade {

    public static final BigDecimal ZERO = BigDecimal.ZERO;
    public static final int CASAS_MAXIMAS = 3;
    private static final BigDecimal LIMITE = new BigDecimal("999999999");

    private Quantidade() {}

    public static BigDecimal de(long valor) {
        return BigDecimal.valueOf(valor);
    }

    /** Sem zeros sobrando e sem notacao cientifica. Nulo continua nulo. */
    public static BigDecimal normalizar(BigDecimal valor) {
        if (valor == null) {
            return null;
        }
        if (valor.signum() == 0) {
            return ZERO;
        }
        BigDecimal curto = valor.stripTrailingZeros();
        return curto.scale() < 0 ? curto.setScale(0) : curto;
    }

    /** Para o que vem de fora: recusa o que o banco arredondaria ou nao guardaria. Nulo continua nulo. */
    public static BigDecimal aceitar(BigDecimal valor) {
        if (valor == null) {
            return null;
        }
        // Os limites vem antes: um numero como 1e999999999 esgotaria a memoria ao ser normalizado.
        if (valor.precision() - (long) valor.scale() > 9 || valor.scale() > 30 || valor.abs().compareTo(LIMITE) > 0) {
            throw new IllegalArgumentException("Quantidade fora do limite.");
        }
        BigDecimal normal = normalizar(valor);
        if (normal.scale() > CASAS_MAXIMAS) {
            throw new IllegalArgumentException("A quantidade aceita no máximo " + CASAS_MAXIMAS + " casas decimais.");
        }
        return normal;
    }

    /** O numero lido de um pedido em JSON, sem passar por double. Nulo continua nulo. */
    public static BigDecimal ler(Object numero) {
        return numero == null ? null : aceitar(new BigDecimal(((Number) numero).toString()));
    }

    /** Coluna sem valor vale zero. */
    public static BigDecimal ler(ResultSet rs, String coluna) throws SQLException {
        BigDecimal valor = rs.getBigDecimal(coluna);
        return valor == null ? ZERO : normalizar(valor);
    }

    public static BigDecimal ler(ResultSet rs, int coluna) throws SQLException {
        BigDecimal valor = rs.getBigDecimal(coluna);
        return valor == null ? ZERO : normalizar(valor);
    }

    public static <T> BigDecimal somar(java.util.Collection<T> itens,
                                       java.util.function.Function<? super T, BigDecimal> campo) {
        return normalizar(itens.stream().map(campo).reduce(ZERO, BigDecimal::add));
    }

    /** Para mensagens e documentos: 1,5 */
    public static String formatar(BigDecimal valor) {
        return normalizar(valor == null ? ZERO : valor).toPlainString().replace('.', ',');
    }
}
