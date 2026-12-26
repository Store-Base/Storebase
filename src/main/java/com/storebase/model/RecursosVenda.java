package com.storebase.model;

import java.math.BigDecimal;

/**
 * As funcoes de venda que a empresa liga se quiser. Ao salvar, o que vier nulo continua como estava.
 *
 * @param indicacaoValor o credito de quem indicou
 * @param indicacaoCompraMinima o quanto a compra do indicado precisa somar, ja sem as devolucoes
 */
public record RecursosVenda(Boolean telaCliente, String mensagemTelaCliente, Boolean fotoTelaCliente,
                            Boolean vendaRepetida, Boolean versoesOrcamento, Boolean indicacao,
                            BigDecimal indicacaoValor, BigDecimal indicacaoCompraMinima, Boolean leveJunto) {

    public static final RecursosVenda PADRAO = new RecursosVenda(false, "Obrigado pela preferência!", true, false,
            false, false, BigDecimal.ZERO.setScale(2), BigDecimal.ZERO.setScale(2), false);
}
