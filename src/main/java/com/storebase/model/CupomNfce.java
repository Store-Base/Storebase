package com.storebase.model;

import java.math.BigDecimal;
import java.util.List;

/** O que o DANFE NFC-e imprime, lido do proprio XML assinado. */
public record CupomNfce(String emitente, String cnpj, String inscricaoEstadual, String endereco,
                        String consumidor, List<Item> itens, BigDecimal valorProdutos, BigDecimal desconto,
                        BigDecimal outros, BigDecimal valorTotal, List<Pagamento> pagamentos) {

    public record Item(String codigo, String descricao, BigDecimal quantidade, String unidade,
                       BigDecimal valorUnitario, BigDecimal valorTotal) {
    }

    public record Pagamento(String nome, BigDecimal valor) {
    }
}
