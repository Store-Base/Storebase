package com.storebase.model;

import java.math.BigDecimal;
/** Regra unica de alerta de estoque: Estoque, Dashboard e Relatorios usam esta classe. */
public enum SituacaoEstoque {
    OK, BAIXO, CRITICO;

    /** Critico abaixo da metade do minimo, baixo abaixo do minimo e ok no resto. */
    public static SituacaoEstoque de(BigDecimal quantidade, BigDecimal estoqueMinimo) {
        if (quantidade.add(quantidade).compareTo(estoqueMinimo) < 0) return CRITICO;
        if (quantidade.compareTo(estoqueMinimo) < 0) return BAIXO;
        return OK;
    }
}
