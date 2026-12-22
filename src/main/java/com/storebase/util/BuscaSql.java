package com.storebase.util;

import java.text.Normalizer;
import java.util.Locale;

/** Busca por texto que ignora acentos e maiusculas, sem extensao do PostgreSQL. */
public final class BuscaSql {

    private static final String COM_ACENTO = "ÁÀÂÃÄÉÈÊËÍÌÎÏÓÒÔÕÖÚÙÛÜÇÑáàâãäéèêëíìîïóòôõöúùûüçñ";
    private static final String SEM_ACENTO = "aaaaaeeeeiiiiooooouuuucnaaaaaeeeeiiiiooooouuuucn";

    private BuscaSql() {}

    /** Condicao com um parametro, preenchido com {@link #contem}. A coluna e sempre nome fixo do codigo. */
    public static String coluna(String coluna) {
        return "lower(translate(" + coluna + ", '" + COM_ACENTO + "', '" + SEM_ACENTO + "')) LIKE ?";
    }

    /** Termo entre curingas; % e _ digitados valem como texto. */
    public static String contem(String termo) {
        String normalizado = Normalizer.normalize(termo.trim(), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT);
        return "%" + normalizado.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
    }

    /** Codigo automatico procurado: 12 e 000012 acham o id 12. Zero (nenhum) se o termo nao for so numero. */
    public static long codigo(String termo) {
        String limpo = termo.trim();
        return limpo.matches("\\d{1,18}") ? Long.parseLong(limpo) : 0;
    }
}
