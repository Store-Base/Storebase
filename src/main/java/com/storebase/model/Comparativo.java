package com.storebase.model;

import java.math.BigDecimal;
import java.util.List;

/** Uma linha por loja, das empresas pedidas. As vendas sao do periodo; o estoque e o de agora. */
public record Comparativo(List<Linha> linhas) {

    /**
     * @param faturamento total das vendas menos o devolvido, como no relatorio de faturamento
     * @param valorEstoque pelo custo
     */
    public record Linha(int empresaId, String empresa, int lojaId, String loja, boolean lojaAtiva, int vendas,
                        BigDecimal faturamento, BigDecimal desconto, BigDecimal devolvido, int itens, int estoque,
                        BigDecimal valorEstoque, int abaixoDoMinimo) {
    }
}
