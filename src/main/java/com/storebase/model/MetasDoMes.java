package com.storebase.model;

import java.math.BigDecimal;
import java.util.List;

/**
 * Metas de venda de um mes e quanto ja foi vendido.
 *
 * @param mes          AAAA-MM
 * @param loja         soma as vendas de todos
 * @param funcionarios os ativos e quem mais tiver meta ou venda no mes
 */
public record MetasDoMes(String mes, Andamento loja, List<DoFuncionario> funcionarios) {

    /** @param valor nulo quando nao ha meta */
    public record Andamento(BigDecimal valor, BigDecimal vendido) {
    }

    public record DoFuncionario(int id, String nome, String cargo, boolean ativo, BigDecimal valor, BigDecimal vendido) {
    }

    /** So a meta de quem pergunta. */
    public record Minha(String mes, BigDecimal valor, BigDecimal vendido) {
    }

    /** Valor nulo ou zero tira a meta. O funcionario que nao vier fica como esta. */
    public record Entrada(BigDecimal loja, List<Item> funcionarios) {

        public record Item(Integer id, BigDecimal valor) {
        }
    }
}
