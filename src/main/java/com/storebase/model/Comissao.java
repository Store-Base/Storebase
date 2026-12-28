package com.storebase.model;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * O que um profissional ganha pela ordem entregue.
 *
 * @param contaPagarId nulo enquanto nao foi para Contas a pagar
 * @param pago         a conta a pagar ja foi quitada
 * @param motivo       por que foi cancelada
 */
public record Comissao(int id, int ordemId, int usuarioId, String profissional, String cliente,
                       BigDecimal baseServico, BigDecimal valorServico, BigDecimal basePeca, BigDecimal valorPeca,
                       LocalDateTime criadaEm, Integer contaPagarId, boolean pago, LocalDateTime canceladaEm,
                       String motivo) {

    @JsonProperty
    public BigDecimal total() {
        return valorServico.add(valorPeca);
    }

    public record Regra(int usuarioId, String profissional, BigDecimal percentualServico, BigDecimal percentualPeca) {
    }

    /** @param percentual nulo: vale o do profissional */
    public record PorServico(int servicoId, String servico, BigDecimal percentual) {
    }

    public record Regras(List<Regra> profissionais, List<PorServico> servicos) {
    }

    /** As comissoes escolhidas e o dia em que as contas vencem. */
    public record Pagamento(List<Integer> ids, LocalDate vencimento) {
    }

    public record Cancelamento(String motivo) {
    }
}
