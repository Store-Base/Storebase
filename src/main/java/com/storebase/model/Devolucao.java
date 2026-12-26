package com.storebase.model;

import com.storebase.util.Qtd;
import java.math.BigDecimal;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.storebase.util.Dinheiro;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Devolucao de itens de uma venda.
 *
 * @param valorDinheiro o que voltou para o cliente fora do sistema (dinheiro, PIX, estorno)
 * @param valorCredito  o que virou credito do cliente na loja
 * @param valorAbatido  o que deixou de ser cobrado de uma venda a prazo
 */
public record Devolucao(int id, int vendaId, LocalDateTime data, String cliente, String documento,
                        String funcionario, BigDecimal valorDinheiro, BigDecimal valorCredito,
                        BigDecimal valorAbatido, String motivo, List<Item> itens) {

    @JsonProperty
    public BigDecimal valorTotal() {
        return Dinheiro.arredondar(valorDinheiro.add(valorCredito).add(valorAbatido));
    }

    public record Item(int produtoId, String nome, String codigo, BigDecimal quantidade, BigDecimal valor,
                       boolean voltouEstoque) {
    }

    /**
     * O que ainda pode ser devolvido de uma venda.
     *
     * @param dinheiroDisponivel maximo que pode voltar em dinheiro; o que foi pago com credito volta como credito
     * @param aReceber           o que o cliente ainda deve da venda: a devolucao abate isso antes de devolver algo
     */
    public record Disponivel(Venda venda, BigDecimal dinheiroDisponivel, BigDecimal aReceber,
                             List<ItemDisponivel> itens) {
    }

    /** @param valorPago o que o cliente pagou pela quantidade vendida, com os descontos e os juros */
    public record ItemDisponivel(int produtoId, String nome, String codigo, BigDecimal quantidade,
                                 BigDecimal quantidadeDevolvida, BigDecimal valorPago, BigDecimal valorDevolvido) {
    }

    /**
     * @param clienteId      so faz falta na venda avulsa, para o credito ter dono
     * @param formaDevolucao como o dinheiro voltou, para o caixa; nula, a mesma forma da venda
     */
    public record Pedido(int vendaId, Integer clienteId, boolean gerarCredito, String motivo,
                         String formaDevolucao, List<ItemPedido> itens, Integer planoContaId, Integer motivoId) {

        /** Com o tipo automatico. */
        public Pedido(int vendaId, Integer clienteId, boolean gerarCredito, String motivo, String formaDevolucao,
                      List<ItemPedido> itens) {
            this(vendaId, clienteId, gerarCredito, motivo, formaDevolucao, itens, null, null);
        }
    }

    /** @param voltaEstoque falso quando o produto voltou com defeito e nao pode ser vendido */
    public record ItemPedido(int produtoId, @Qtd BigDecimal quantidade, boolean voltaEstoque) {
    }
}
