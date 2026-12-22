package com.storebase.util;

import java.util.Map;

/** Codigo do municipio no IBGE: 7 digitos, e os 2 primeiros sao o codigo da UF. */
public final class MunicipioUtil {

    private static final Map<String, String> CODIGO_DA_UF = Map.ofEntries(
            Map.entry("RO", "11"), Map.entry("AC", "12"), Map.entry("AM", "13"), Map.entry("RR", "14"),
            Map.entry("PA", "15"), Map.entry("AP", "16"), Map.entry("TO", "17"),
            Map.entry("MA", "21"), Map.entry("PI", "22"), Map.entry("CE", "23"), Map.entry("RN", "24"),
            Map.entry("PB", "25"), Map.entry("PE", "26"), Map.entry("AL", "27"), Map.entry("SE", "28"),
            Map.entry("BA", "29"),
            Map.entry("MG", "31"), Map.entry("ES", "32"), Map.entry("RJ", "33"), Map.entry("SP", "35"),
            Map.entry("PR", "41"), Map.entry("SC", "42"), Map.entry("RS", "43"),
            Map.entry("MS", "50"), Map.entry("MT", "51"), Map.entry("GO", "52"), Map.entry("DF", "53"));

    private MunicipioUtil() {}

    public static void validarUf(String uf) {
        if (uf == null || !CODIGO_DA_UF.containsKey(uf)) {
            throw new IllegalArgumentException("UF inválida.");
        }
    }

    /** Codigo de outra UF faria a regra tributaria nunca ser encontrada. */
    public static void validarCodigoIbge(String codigoIbge, String uf) {
        if (codigoIbge == null || !codigoIbge.matches("\\d{7}")) {
            throw new IllegalArgumentException("Código IBGE deve ter 7 dígitos.");
        }
        if (!codigoIbge.startsWith(CODIGO_DA_UF.get(uf))) {
            throw new IllegalArgumentException("O código IBGE " + codigoIbge + " não é de um município de " + uf + ".");
        }
    }
}
