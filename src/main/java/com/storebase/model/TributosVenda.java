package com.storebase.model;

import java.util.List;

/**
 * Tributos gravados no momento da venda. Mudar a matriz depois nao altera nada aqui.
 *
 * @param itens  so os que tinham regra vigente na venda; os CST de ICMS e de IPI nao sao guardados
 * @param totais soma desses itens, ou nulo quando a venda nao tem tributo gravado
 */
public record TributosVenda(List<SimulacaoTributos.Item> itens, SimulacaoTributos.Totais totais) {
}
