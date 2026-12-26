package com.storebase.model;

/** "Leve junto": sugestao de outro produto na hora da venda. */
public final class LeveJunto {

    private LeveJunto() {}

    /** Um par escolhido a mao. */
    public record Par(int produtoId, String produtoNome, int sugeridoId, String sugeridoNome) {
    }

    /**
     * @param fixo escolhido a mao; falso, saiu das vendas
     * @param vezes em quantas vendas apareceu junto, quando nao e fixo
     */
    public record Sugestao(int produtoId, boolean fixo, int vezes) {
    }
}
