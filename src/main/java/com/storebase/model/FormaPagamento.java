package com.storebase.model;

/**
 * Forma de pagamento aceita na venda e no orcamento.
 *
 * @param codigo         o que fica gravado na venda. Nao muda depois do cadastro
 * @param maximoParcelas de 1 a 12. Com 1, a forma so aceita pagamento a vista
 * @param aPrazo         a venda nesta forma gera conta a receber, e o dinheiro so entra na baixa
 * @param diasPrazo      dias da venda ate a primeira parcela, e entre uma parcela e outra
 */
public record FormaPagamento(String codigo, String nome, Integer maximoParcelas, Boolean ativo, Boolean aPrazo,
                             Integer diasPrazo) {

    /** Forma a vista. */
    public FormaPagamento(String codigo, String nome, Integer maximoParcelas, Boolean ativo) {
        this(codigo, nome, maximoParcelas, ativo, false, 30);
    }

    /** O que fica na venda paga em mais de uma forma; as partes estao em pagamento_venda. */
    public static final String VARIAS = "VARIAS";

    /** Venda paga so com o credito do cliente. Nao fica no cadastro nem aparece entre as opcoes. */
    public static final FormaPagamento CREDITO_DO_CLIENTE =
            new FormaPagamento("CREDITO_DO_CLIENTE", "Crédito do cliente", 1, true);

    /** Pedido com sinal: o restante fica a receber na entrega. Tambem nao fica no cadastro. */
    public static final FormaPagamento SINAL =
            new FormaPagamento("SINAL", "Sinal e restante na entrega", 1, true, true, 0);
}
