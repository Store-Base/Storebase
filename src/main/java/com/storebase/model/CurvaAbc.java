package com.storebase.model;

import java.math.BigDecimal;
import java.util.List;

/**
 * Produtos de um periodo classificados pelo faturamento.
 *
 * @param total    soma dos produtos, com o desconto e sem os impostos, os juros e o devolvido
 * @param classes  sempre A, B e C, nessa ordem, mesmo sem produto
 * @param produtos do que mais faturou ao que menos faturou
 * @param semGiro  os ativos sem venda no periodo, a classe D
 */
public record CurvaAbc(BigDecimal total, List<Resumo> classes, List<Item> produtos, List<SemGiro> semGiro) {

    public enum Classe { A, B, C }

    /** @param participacao percentual do total, como em Item */
    public record Resumo(Classe classe, int quantidadeProdutos, BigDecimal total, BigDecimal participacao) {
    }

    /** @param acumulado participacao deste produto somada a de todos os que faturaram mais
     *  @param lucro       faturamento menos o custo do vendido, nulo quando falta o custo
     */
    public record Item(int id, String nome, String codigo, String categoria, BigDecimal quantidade, BigDecimal total,
                       BigDecimal participacao, BigDecimal acumulado, Classe classe, BigDecimal lucro,
                       Classe classeLucro) {
    }

    /** @param novo cadastrado dentro do periodo: ainda nao teve o periodo inteiro para vender */
    public record SemGiro(int id, String nome, String codigo, String categoria, boolean novo) {
    }
}
