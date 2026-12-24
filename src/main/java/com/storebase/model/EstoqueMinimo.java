package com.storebase.model;

import java.util.List;

/**
 * O minimo de um produto em cada loja ativa.
 *
 * @param padrao o do cadastro do produto, que vale onde nao ha um proprio
 */
public record EstoqueMinimo(int produtoId, String produto, int padrao, List<DaLoja> lojas) {

    /** @param minimo nulo quando a loja segue o padrao */
    public record DaLoja(int lojaId, String loja, int quantidade, Integer minimo) {
    }

    /** @param minimo nulo volta a loja para o padrao */
    public record Escolha(int lojaId, Integer minimo) {
    }
}
