package com.storebase.model;

import com.storebase.util.Dinheiro;

import java.time.LocalDate;
import java.util.List;

/**
 * Vendas de um periodo no dashboard, com as mesmas contas do relatorio de vendas.
 *
 * @param porDia so os dias com venda, em ordem
 */
public record VendasPeriodo(int quantidade, double total, double ticketMedio, List<Dia> porDia) {

    public record Dia(LocalDate data, int quantidade, double total) {
    }

    public static VendasPeriodo de(List<Dia> porDia) {
        int quantidade = porDia.stream().mapToInt(Dia::quantidade).sum();
        double total = Dinheiro.arredondar(porDia.stream().mapToDouble(Dia::total).sum());
        return new VendasPeriodo(quantidade, total, quantidade == 0 ? 0 : Dinheiro.arredondar(total / quantidade), porDia);
    }
}
