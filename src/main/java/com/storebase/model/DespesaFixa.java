package com.storebase.model;

import java.math.BigDecimal;

/**
 * Uma conta que se repete todo mes, como o aluguel.
 *
 * @param inicio primeiro mes, no formato AAAA-MM
 * @param fim    ultimo mes, ou nulo enquanto nao acaba
 */
public record DespesaFixa(int id, String descricao, Integer fornecedorId, String fornecedor, Integer planoContaId,
                          BigDecimal valor, Integer diaVencimento, String inicio, String fim, Boolean ativo) {
}
