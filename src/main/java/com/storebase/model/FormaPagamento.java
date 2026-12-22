package com.storebase.model;

/**
 * Forma de pagamento aceita na venda e no orcamento.
 *
 * @param codigo         o que fica gravado na venda. Nao muda depois do cadastro
 * @param maximoParcelas de 1 a 12. Com 1, a forma so aceita pagamento a vista
 */
public record FormaPagamento(String codigo, String nome, Integer maximoParcelas, Boolean ativo) {
}
