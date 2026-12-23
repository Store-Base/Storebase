package com.storebase.model;

import java.math.BigDecimal;

/**
 * Por que o estoque mudou.
 *
 * @param custo  custo unitario do movimento; nulo usa o custo do cadastro do produto
 * @param lojaId loja em que o estoque muda; nulo e a loja em que se esta trabalhando
 */
public record OrigemEstoque(Tipo tipo, Integer vendaId, Integer devolucaoId, Integer entradaId, BigDecimal custo,
                            String motivo, Integer lojaId) {

    /** INICIAL e o que ja estava no estoque quando o historico comecou (M28). */
    public enum Tipo {
        INICIAL, CADASTRO, EDICAO, ENTRADA, ENTRADA_NOTA, AJUSTE, VENDA, CANCELAMENTO, DEVOLUCAO, TRANSFERENCIA
    }

    public static OrigemEstoque de(Tipo tipo) {
        return de(tipo, null);
    }

    public static OrigemEstoque de(Tipo tipo, String motivo) {
        return new OrigemEstoque(tipo, null, null, null, null, motivo, null);
    }

    public static OrigemEstoque venda(int vendaId) {
        return new OrigemEstoque(Tipo.VENDA, vendaId, null, null, null, null, null);
    }

    /** A mercadoria volta para a loja que vendeu. */
    public static OrigemEstoque cancelamento(int vendaId, String motivo, Integer lojaId) {
        return new OrigemEstoque(Tipo.CANCELAMENTO, vendaId, null, null, null, motivo, lojaId);
    }

    public static OrigemEstoque devolucao(int vendaId, int devolucaoId, String motivo) {
        return new OrigemEstoque(Tipo.DEVOLUCAO, vendaId, devolucaoId, null, null, motivo, null);
    }

    public static OrigemEstoque nota(int entradaId, BigDecimal custo) {
        return new OrigemEstoque(Tipo.ENTRADA_NOTA, null, null, entradaId, custo, null, null);
    }
}
