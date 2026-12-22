package com.storebase.model;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/**
 * Regimes tributarios das empresas no Brasil. O CRT e o codigo que a NF-e usa: Lucro Presumido, Real e
 * Arbitrado tem o mesmo, porque a diferenca entre eles esta no imposto de renda, e nao na venda.
 */
public enum RegimeTributario {
    MEI(4, List.of(RegimeTributario.SIMPLES)),
    SIMPLES_NACIONAL(1, List.of(RegimeTributario.SIMPLES, RegimeTributario.REGULAR)),
    SIMPLES_EXCESSO_SUBLIMITE(2, List.of(RegimeTributario.SIMPLES, RegimeTributario.REGULAR)),
    LUCRO_PRESUMIDO(3, List.of(RegimeTributario.REGULAR)),
    LUCRO_REAL(3, List.of(RegimeTributario.REGULAR)),
    LUCRO_ARBITRADO(3, List.of(RegimeTributario.REGULAR));

    /** IBS e CBS calculados na venda. */
    public static final String REGULAR = "REGULAR";
    /** IBS e CBS dentro da guia do Simples Nacional. */
    public static final String SIMPLES = "SIMPLES";

    public static final int CRT_SIMPLES = 1;
    public static final int CRT_EXCESSO = 2;
    public static final int CRT_NORMAL = 3;
    public static final int CRT_MEI = 4;

    private final int crt;
    private final List<String> regimesIbsCbs;

    RegimeTributario(int crt, List<String> regimesIbsCbs) {
        this.crt = crt;
        this.regimesIbsCbs = regimesIbsCbs;
    }

    public int crt() {
        return crt;
    }

    /** O que o regime permite. Com uma opcao so, ela vale sem precisar escolher. */
    public List<String> regimesIbsCbs() {
        return regimesIbsCbs;
    }

    /** Vazio no CRT 3, que nao diz qual dos tres lucros e. */
    public static Optional<RegimeTributario> doCrt(Integer crt) {
        if (crt == null || crt == CRT_NORMAL) {
            return Optional.empty();
        }
        return Arrays.stream(values()).filter(regime -> regime.crt == crt).findFirst();
    }

    /** O Simples e o MEI usam CSOSN no lugar do CST do ICMS. */
    public static boolean usaCsosn(int crt) {
        return crt == CRT_SIMPLES || crt == CRT_MEI;
    }
}
