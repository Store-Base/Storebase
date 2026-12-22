package com.storebase.model;

import java.util.Set;

/**
 * O que a venda de um item tem de fiscal, alem da regra da matriz.
 *
 * @param cfop  nulo, assim como o CST, quando os dados da loja nao foram cadastrados
 * @param cst   CST do ICMS ou, no Simples e no MEI, CSOSN
 * @param somam tributos que o regime da loja e a data deixam somar ao total
 */
public record OperacaoFiscal(String cfop, String cst, Set<Tributo> somam) {

    /** Sem os dados da loja: calcula os valores e nao soma nenhum. */
    public static final OperacaoFiscal SEM_DADOS = new OperacaoFiscal(null, null, Set.of());
}
