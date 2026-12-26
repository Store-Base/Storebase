package com.storebase.model;

import com.storebase.util.Qtd;
import java.math.BigDecimal;
import java.util.List;

/** A senha do gerente, dada na propria tela. */
public final class Autorizacao {

    private Autorizacao() {}

    public enum Acao {
        DESCONTO("Desconto acima do limite"),
        CANCELAR_VENDA("Cancelamento de pedido de venda registrado"),
        CANCELAR_ITEM("Retirada de item do pedido de venda"),
        DESCARTAR_VENDA("Cancelamento de venda não finalizada"),
        PERDA("Perda de estoque acima do limite");

        private final String nome;

        Acao(String nome) {
            this.nome = nome;
        }

        public String nome() { return nome; }
    }

    /**
     * Quais acoes pedem a senha e quem pode da-la, alem dos administradores. Ao salvar, o que vier nulo fica como
     * estava.
     */
    public record Configuracao(Boolean desconto, Boolean cancelarVenda, Boolean cancelarItem, Boolean descartarVenda,
                               List<Integer> autorizadores) {

        public static final Configuracao PADRAO = new Configuracao(true, true, false, false, List.of());

        public boolean pede(Acao acao) {
            return Boolean.TRUE.equals(switch (acao) {
                case DESCONTO -> desconto;
                case CANCELAR_VENDA -> cancelarVenda;
                case CANCELAR_ITEM -> cancelarItem;
                case DESCARTAR_VENDA -> descartarVenda;
                // O limite em dinheiro fica na tela de Perdas e quebras, que e quem decide quando pedir.
                case PERDA -> Boolean.TRUE;
            });
        }
    }

    /** @param descontoUnitario em reais, por unidade */
    public record Item(int produtoId, @Qtd BigDecimal quantidade, BigDecimal descontoUnitario) {
    }

    /**
     * @param desconto desconto total da venda, na autorizacao de desconto
     * @param vendaId  a venda registrada que sera cancelada
     * @param esperaId a venda nao finalizada que sera descartada
     * @param detalhe  o que a tela mostrava, para a auditoria
     */
    public record Pedido(Acao acao, String login, String senha, String motivo, String detalhe, BigDecimal desconto,
                         List<Item> itens, Integer vendaId, Integer esperaId) {
    }

    public record Dada(int id, String autorizador) {
    }
}
