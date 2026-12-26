package com.storebase.service;

import java.util.List;

/** As paletas prontas. As cores de cada uma ficam no index.css da tela. */
public final class Paletas {

    public static final List<String> TODAS = List.of("azul", "verde", "petroleo", "roxo", "vinho", "terra", "grafite");

    private Paletas() {}

    /** Nula ou vazia: sem escolha. */
    static String conferir(String paleta) {
        if (paleta == null || paleta.isBlank()) {
            return null;
        }
        if (!TODAS.contains(paleta)) {
            throw new IllegalArgumentException("Tema desconhecido.");
        }
        return paleta;
    }
}
