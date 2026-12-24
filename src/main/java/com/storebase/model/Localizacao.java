package com.storebase.model;

/**
 * Onde o produto fica na empresa. Cada parte e um texto curto, como "3", "B" ou "Fundos"; vazia quando nao se usa.
 *
 * @param corredor nulo, com os outros dois, numa chamada que nao quer mudar o lugar
 */
public record Localizacao(String corredor, String prateleira, String gaveta) {

    public static final int TAMANHO = 20;
    public static final Localizacao VAZIA = new Localizacao(null, null, null);

    /** Como as tres partes se chamam nesta empresa. */
    public record Nomes(String corredor, String prateleira, String gaveta) {

        public static final Nomes PADRAO = new Nomes("Corredor", "Prateleira", "Gaveta");
    }
}
