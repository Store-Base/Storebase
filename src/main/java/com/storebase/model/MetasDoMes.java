package com.storebase.model;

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
    public record Andamento(Double valor, double vendido) {
    }

    public record DoFuncionario(int id, String nome, String cargo, boolean ativo, Double valor, double vendido) {
    }

    /** So a meta de quem pergunta. */
    public record Minha(String mes, Double valor, double vendido) {
    }

    /** Valor nulo ou zero tira a meta. O funcionario que nao vier fica como esta. */
    public record Entrada(Double loja, List<Item> funcionarios) {

        public record Item(Integer id, Double valor) {
        }
    }
}
