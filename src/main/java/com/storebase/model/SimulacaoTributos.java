package com.storebase.model;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

/**
 * Tributos de uma venda ainda aberta. A simulacao nao grava nada.
 *
 * @param reformaAtiva falso quando a Reforma esta desligada: itens e avisos vem vazios, e totais, nulo
 * @param inicioCobranca quando IBS, CBS e IS passam a somar ao total, ou nulo se o dia ja chegou
 */
public record SimulacaoTributos(boolean reformaAtiva, List<Item> itens, Totais totais, List<String> avisos,
                                LocalDate inicioCobranca) {

    /**
     * @param valor    valor do item ja com a parte dele no desconto
     * @param tributos nulo, assim como os codigos, quando nao ha regra vigente para o item
     */
    public record Item(int produtoId, String nomeProduto, String ncm,
                       String cstIbsCbs,
                       @JsonProperty("cClassTrib") String cClassTrib,
                       String cfop, String cstIcms, String cstIpi,
                       BigDecimal valor, ResultadoImposto tributos) {
    }

    /**
     * @param valorProdutos    soma dos itens, com o desconto
     * @param totalReforma     CBS, IBS e IS, somando ou nao ao total
     * @param totalLegado      ICMS, ICMS-ST e IPI, somando ou nao ao total
     * @param totalSomado      o que os tributos acrescentam ao total da venda
     * @param totalComTributos valorProdutos mais totalSomado, antes dos juros
     * @param somados          tributos que entraram no totalSomado
     */
    public record Totais(BigDecimal valorProdutos, BigDecimal valorCbs, BigDecimal valorIbsUf,
                         BigDecimal valorIbsMun, BigDecimal valorIs, BigDecimal valorIcms, BigDecimal valorIcmsSt,
                         BigDecimal valorIpi, BigDecimal totalReforma, BigDecimal totalLegado,
                         BigDecimal totalSomado, BigDecimal totalComTributos, Set<Tributo> somados) {
    }
}
