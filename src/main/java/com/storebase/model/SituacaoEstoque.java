package com.storebase.model;

/** Regra unica de alerta de estoque: Estoque, Dashboard e Relatorios usam esta classe. */
public enum SituacaoEstoque {
    OK, BAIXO, CRITICO;

    /** Critico abaixo da metade do minimo, baixo abaixo do minimo e ok no resto. */
    public static SituacaoEstoque de(int quantidade, int estoqueMinimo) {
        if (quantidade < estoqueMinimo / 2.0) return CRITICO;
        if (quantidade < estoqueMinimo) return BAIXO;
        return OK;
    }
}
