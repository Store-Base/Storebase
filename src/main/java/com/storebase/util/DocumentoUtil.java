package com.storebase.util;

import java.util.Locale;

/** CPF e CNPJ, inclusive o CNPJ com letras nas 12 primeiras posicoes. */
public final class DocumentoUtil {

    public enum Tipo { CPF, CNPJ }

    private static final int[] PESOS_CPF = {11, 10, 9, 8, 7, 6, 5, 4, 3, 2};
    private static final int[] PESOS_CNPJ = {6, 5, 4, 3, 2, 9, 8, 7, 6, 5, 4, 3, 2};

    private DocumentoUtil() {}

    /** Tira a mascara e deixa as letras maiusculas. Nulo vira texto vazio. */
    public static String limpar(String documento) {
        return documento == null ? "" : documento.replaceAll("[^0-9A-Za-z]", "").toUpperCase(Locale.ROOT);
    }

    /** O tipo sai da quantidade de caracteres; nulo quando nao e nem CPF nem CNPJ. */
    public static Tipo tipo(String documento) {
        return switch (limpar(documento).length()) {
            case 11 -> Tipo.CPF;
            case 14 -> Tipo.CNPJ;
            default -> null;
        };
    }

    public static boolean valido(String documento) {
        String limpo = limpar(documento);
        Tipo tipo = tipo(limpo);
        if (tipo == null || limpo.chars().distinct().count() == 1) {
            return false; // 111.111.111-11 passa na conta, mas nao existe
        }
        if (!limpo.matches(tipo == Tipo.CPF ? "\\d{11}" : "[0-9A-Z]{12}\\d{2}")) {
            return false;
        }
        int[] pesos = tipo == Tipo.CPF ? PESOS_CPF : PESOS_CNPJ;
        int base = limpo.length() - 2;
        return digito(limpo, base, pesos) == limpo.charAt(base) - '0'
                && digito(limpo, base + 1, pesos) == limpo.charAt(base + 1) - '0';
    }

    /** Chave de acesso da NF-e: 44 posicoes, com o digito no fim. As letras sao do CNPJ alfanumerico. */
    public static boolean chaveValida(String chave) {
        if (chave == null || !chave.matches("[0-9A-Z]{43}\\d")) {
            return false;
        }
        int soma = 0;
        for (int i = 0; i < 43; i++) {
            soma += (chave.charAt(42 - i) - '0') * (2 + i % 8); // pesos de 2 a 9, da direita para a esquerda
        }
        int resto = soma % 11;
        return chave.charAt(43) - '0' == (resto < 2 ? 0 : 11 - resto);
    }

    /** Modulo 11. Cada caractere vale o codigo ASCII menos 48: '0' vale 0 e 'A' vale 17. */
    private static int digito(String documento, int quantidade, int[] pesos) {
        int soma = 0;
        for (int i = 0; i < quantidade; i++) {
            soma += (documento.charAt(i) - '0') * pesos[pesos.length - quantidade + i];
        }
        int resto = soma % 11;
        return resto < 2 ? 0 : 11 - resto;
    }
}
