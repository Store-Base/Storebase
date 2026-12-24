package com.storebase.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Tudo sobre um cliente numa tela. A parte de uma tela que a pessoa nao tem vem nula.
 *
 * @param contas     so para quem le contas a receber
 * @param orcamentos so para quem tem a tela de orcamentos
 * @param ordens     so para quem tem a tela de ordens de servico
 */
public record FichaCliente(Cliente cliente, Resumo resumo, List<Venda> compras, List<ContaReceber> contas,
                           List<MovimentoCredito> credito, List<Orcamento> orcamentos, List<Ordem> ordens) {

    /**
     * @param compras       vendas nao canceladas
     * @param totalComprado sem as devolucoes
     * @param emAberto      nulo para quem nao le contas a receber, como o vencido
     */
    public record Resumo(int compras, BigDecimal totalComprado, LocalDate ultimaCompra, BigDecimal emAberto,
                         BigDecimal vencido, BigDecimal saldoCredito, BigDecimal limiteCredito) {
    }

    public record Orcamento(int id, LocalDateTime data, BigDecimal total, String status, LocalDate validoAte) {
    }

    /** @param total a mao de obra mais as pecas */
    public record Ordem(int id, LocalDateTime abertaEm, String equipamento, String status, BigDecimal total) {
    }
}
