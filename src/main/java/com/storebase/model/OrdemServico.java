package com.storebase.model;

import com.storebase.util.Qtd;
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
public record OrdemServico(int id, int clienteId, String cliente, String equipamento,
                           String defeito, String servico, String observacoes, Integer tecnicoId, String tecnico,
                           LocalDate previsao, BigDecimal valorServico, Status status, LocalDateTime abertaEm,
                           LocalDateTime encerradaEm, Integer pedidoId, Integer contaReceberId, Detalhes detalhes,
                           List<ItemServico> servicos, List<Peca> itens, Integer itemId, Integer etapaId) {

    /** O que se anota do que entrou na loja, o que se achou nele e a resposta do cliente ao orcamento. */
    public record Detalhes(String marcaModelo, String numeroSerie, String acessorios, Prioridade prioridade,
                           Integer garantiaDias, String laudo, Aprovacao aprovacao, String aprovacaoPor,
                           LocalDateTime aprovacaoEm) {
    }

    public enum Prioridade { BAIXA, NORMAL, ALTA, URGENTE }

    public enum Aprovacao { PENDENTE, APROVADO, RECUSADO }

    /** Um servico da ordem. Preco, codigo e aliquota ficam os do dia em que entrou. */
    public record ItemServico(Integer servicoId, String descricao, int quantidade, BigDecimal precoUnitario,
                              String codigo, BigDecimal aliquotaIss) {
        public BigDecimal getSubtotal() {
            return Dinheiro.vezes(precoUnitario, quantidade);
        }
    }

    public record Historico(LocalDateTime data, String quem, String texto) {
    }

    public record Resposta(boolean aprovado, String por) {
    }

    public enum Status {
        ABERTA, EM_ANDAMENTO, AGUARDANDO, PRONTA, ENTREGUE, CANCELADA;

        /** Entregue e cancelada nao mudam mais. */
        public boolean encerrada() {
            return this == ENTREGUE || this == CANCELADA;
        }
    }

    public record Peca(int produtoId, String nome, String codigo, BigDecimal quantidade, BigDecimal precoUnitario) {
        public BigDecimal getSubtotal() {
            return Dinheiro.vezes(precoUnitario, quantidade);
        }
    }

    /**
     * @param valorServico mao de obra em um valor so; com servicos na lista, vale a soma deles
     */
    public record Entrada(Integer clienteId, String equipamento, String defeito, String servico, String observacoes,
                          Integer tecnicoId, LocalDate previsao, BigDecimal valorServico, List<ItemEntrada> itens,
                          String marcaModelo, String numeroSerie, String acessorios, Prioridade prioridade,
                          Integer garantiaDias, String laudo, List<ItemServico> servicos, Integer modeloId,
                          Integer itemId) {
    }

    /** O preco nao vem da tela: e o do cadastro no dia em que a peca entrou na ordem. */
    public record ItemEntrada(Integer produtoId, @Qtd BigDecimal quantidade) {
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

    public OrdemServico com(List<ItemServico> lista, List<Peca> pecas) {
        return new OrdemServico(id, clienteId, cliente, equipamento, defeito, servico, observacoes,
                tecnicoId, tecnico, previsao, valorServico, status, abertaEm, encerradaEm, pedidoId, contaReceberId,
                detalhes, lista, pecas, itemId, etapaId);
    }
}
