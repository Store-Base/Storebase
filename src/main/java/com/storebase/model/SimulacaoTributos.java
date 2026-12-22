package com.storebase.model;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.math.BigDecimal;
import java.util.List;

/**
 * Tributos de uma venda ainda aberta. A simulacao nao grava nada.
 *
 * @param reformaAtiva falso quando a Reforma esta desligada: itens e avisos vem vazios, e totais, nulo
 */
public record SimulacaoTributos(boolean reformaAtiva, List<Item> itens, Totais totais, List<String> avisos) {

    /**
     * @param valor    valor do item ja com a parte dele no desconto
     * @param tributos nulo, assim como os codigos, quando nao ha regra vigente para o item
     */
    public record Item(int produtoId, String nomeProduto, String ncm,
                       String cstIbsCbs,
                       @JsonProperty("cClassTrib") String cClassTrib,
                       String cstIcms, String cstIpi,
                       BigDecimal valor, ResultadoImposto tributos) {
    }

    /**
     * @param valorProdutos    soma dos itens, com o desconto
     * @param totalReforma     CBS, IBS e IS, somados por fora do preco
     * @param totalLegado      ICMS e IPI, so informativos
     * @param totalComReforma  valorProdutos mais totalReforma
     */
    public record Totais(BigDecimal valorProdutos, BigDecimal valorCbs, BigDecimal valorIbsUf,
                         BigDecimal valorIbsMun, BigDecimal valorIs, BigDecimal valorIcms, BigDecimal valorIpi,
                         BigDecimal totalReforma, BigDecimal totalLegado, BigDecimal totalComReforma) {
    }
}
