package com.storebase.model;

import com.storebase.util.Dinheiro;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Conserto, instalacao ou outro servico feito para um cliente.
 *
 * @param pedidoId       venda das pecas, gerada na entrega
 * @param contaReceberId mao de obra, lancada na entrega
 */
public record OrdemServico(int id, int lojaId, String loja, int clienteId, String cliente, String equipamento,
                           String defeito, String servico, String observacoes, Integer tecnicoId, String tecnico,
                           LocalDate previsao, BigDecimal valorServico, Status status, LocalDateTime abertaEm,
                           LocalDateTime encerradaEm, Integer pedidoId, Integer contaReceberId, List<Peca> itens) {

    public enum Status {
        ABERTA, EM_ANDAMENTO, AGUARDANDO, PRONTA, ENTREGUE, CANCELADA;

        /** Entregue e cancelada nao mudam mais. */
        public boolean encerrada() {
            return this == ENTREGUE || this == CANCELADA;
        }
    }

    public record Peca(int produtoId, String nome, String codigo, int quantidade, BigDecimal precoUnitario) {
        public BigDecimal getSubtotal() {
            return Dinheiro.vezes(precoUnitario, quantidade);
        }
    }

    public record Entrada(Integer clienteId, String equipamento, String defeito, String servico, String observacoes,
                          Integer tecnicoId, LocalDate previsao, BigDecimal valorServico, List<ItemEntrada> itens) {
    }

    /** O preco nao vem da tela: e o do cadastro no dia em que a peca entrou na ordem. */
    public record ItemEntrada(Integer produtoId, int quantidade) {
    }

    /**
     * Como o cliente paga na entrega.
     *
     * @param maoDeObraRecebida verdadeiro, a mao de obra ja entra como recebida; falso, fica em aberto ate o vencimento
     */
    public record Entrega(String formaPagamento, Integer parcelas, BigDecimal impostosSomados,
                          boolean maoDeObraRecebida, LocalDate vencimento) {
    }

    public record Tecnico(int id, String nome) {
    }

    public BigDecimal getTotalPecas() {
        return Dinheiro.somar(itens, Peca::getSubtotal);
    }

    public BigDecimal getTotal() {
        return Dinheiro.arredondar(valorServico.add(getTotalPecas()));
    }

    public OrdemServico com(List<Peca> pecas) {
        return new OrdemServico(id, lojaId, loja, clienteId, cliente, equipamento, defeito, servico, observacoes,
                tecnicoId, tecnico, previsao, valorServico, status, abertaEm, encerradaEm, pedidoId, contaReceberId,
                pecas);
    }
}
