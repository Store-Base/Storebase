package com.storebase.model;

import java.util.List;

/**
 * Produtos de um periodo classificados pelo faturamento.
 *
 * @param total    soma dos produtos, com o desconto e sem os impostos, os juros e o devolvido
 * @param classes  sempre A, B e C, nessa ordem, mesmo sem produto
 * @param produtos do que mais faturou ao que menos faturou
 */
public record CurvaAbc(double total, List<Resumo> classes, List<Item> produtos) {

    public enum Classe { A, B, C }

    /** @param participacao percentual do total, como em Item */
    public record Resumo(Classe classe, int quantidadeProdutos, double total, double participacao) {
    }

    /** @param acumulado participacao deste produto somada a de todos os que faturaram mais */
    public record Item(int id, String nome, String codigo, String categoria, int quantidade, double total,
                       double participacao, double acumulado, Classe classe) {
    }
}
