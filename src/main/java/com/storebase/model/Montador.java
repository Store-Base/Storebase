package com.storebase.model;

import java.time.LocalDate;
import java.util.List;

/** O montador de relatorios: o que se pode escolher, o que foi escolhido e o resultado. */
public final class Montador {

    private Montador() {}

    public enum Tipo { TEXTO, NUMERO, DINHEIRO, DATA }

    public record Coluna(String chave, String titulo, Tipo tipo) {
    }

    /** @param periodo o nome da data que o periodo filtra; nulo, a fonte nao tem periodo */
    public record Fonte(String chave, String titulo, String periodo, List<Coluna> colunas) {
    }

    /** @param operador CONTEM, IGUAL, DIFERENTE, MAIOR, MENOR, ENTRE, VAZIO ou PREENCHIDO */
    public record Filtro(String coluna, String operador, String valor, String ate) {
    }

    /** @param funcao SOMA, MEDIA, MINIMO ou MAXIMO */
    public record Total(String coluna, String funcao) {
    }

    /**
     * @param colunas as do relatorio em lista; com agrupamento, nao contam
     * @param agrupar ate tres colunas; cada combinacao vira uma linha, com a quantidade de registros
     * @param ordenar chave de uma coluna do resultado; nulo, a ordem da primeira coluna
     */
    public record Pedido(String fonte, List<String> colunas, List<Filtro> filtros, List<String> agrupar,
                         List<Total> totais, String ordenar, boolean decrescente, LocalDate de, LocalDate ate) {
    }

    /**
     * @param resumo   a soma de cada coluna de dinheiro ou quantidade, na posicao dela; nulo nas outras
     * @param cortado  verdadeiro quando havia mais linhas que o limite
     */
    public record Resultado(List<Coluna> colunas, List<List<Object>> linhas, List<Object> resumo, boolean cortado) {
    }

    /** @param definicao as escolhas, em JSON, como a tela as guardou */
    public record Salvo(int id, String nome, String definicao, boolean compartilhado, boolean meu, String dono) {
    }

    public record NovoSalvo(String nome, String definicao, boolean compartilhado) {
    }
}
