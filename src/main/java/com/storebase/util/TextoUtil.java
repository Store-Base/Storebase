package com.storebase.util;

/** Texto livre digitado pelo usuario. */
public final class TextoUtil {

    private TextoUtil() {}

    /** Tira os espacos das pontas; vazio vira nulo. Recusa o que passar do tamanho da coluna. */
    public static String limitar(String texto, int maximo) {
        if (texto == null || texto.isBlank()) {
            return null;
        }
        String limpo = texto.trim();
        if (limpo.length() > maximo) {
            throw new IllegalArgumentException("O texto deve ter até " + maximo + " caracteres.");
        }
        return limpo;
    }
}
