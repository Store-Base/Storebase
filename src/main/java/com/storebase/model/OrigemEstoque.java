package com.storebase.model;

import java.math.BigDecimal;

/**
 * Por que o estoque mudou.
 *
 * @param custo custo unitario do movimento; nulo usa o custo do cadastro do produto
 */
public record OrigemEstoque(Tipo tipo, Integer vendaId, Integer devolucaoId, Integer entradaId, BigDecimal custo,
                            String motivo) {

    /** INICIAL e o que ja estava no estoque quando o historico comecou (M28). */
    public enum Tipo {
        INICIAL, CADASTRO, EDICAO, ENTRADA, ENTRADA_NOTA, AJUSTE, VENDA, CANCELAMENTO, DEVOLUCAO, TRANSFERENCIA, DEVOLUCAO_FORNECEDOR, PRODUCAO, PERDA, ASSINATURA
    }

    public static OrigemEstoque de(Tipo tipo) {
        return de(tipo, null);
    }

    public static OrigemEstoque de(Tipo tipo, String motivo) {
        return new OrigemEstoque(tipo, null, null, null, null, motivo);
    }

    public static OrigemEstoque venda(int vendaId) {
        return new OrigemEstoque(Tipo.VENDA, vendaId, null, null, null, null);
    }

    public static OrigemEstoque cancelamento(int vendaId, String motivo) {
        return new OrigemEstoque(Tipo.CANCELAMENTO, vendaId, null, null, null, motivo);
    }

    public static OrigemEstoque devolucao(int vendaId, int devolucaoId, String motivo) {
        return new OrigemEstoque(Tipo.DEVOLUCAO, vendaId, devolucaoId, null, null, motivo);
    }

    public static OrigemEstoque devolucaoAoFornecedor(int entradaId, String motivo) {
        return new OrigemEstoque(Tipo.DEVOLUCAO_FORNECEDOR, null, null, entradaId, null, motivo);
    }

    public static OrigemEstoque nota(int entradaId, BigDecimal custo) {
        return new OrigemEstoque(Tipo.ENTRADA_NOTA, null, null, entradaId, custo, null);
    }
}
