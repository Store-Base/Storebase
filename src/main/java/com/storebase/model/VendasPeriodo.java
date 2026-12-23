package com.storebase.model;

import java.math.BigDecimal;
import com.storebase.util.Dinheiro;

import java.time.LocalDate;
import java.util.List;

/**
 * Vendas de um periodo no dashboard, com as mesmas contas do relatorio de vendas.
 *
 * @param porDia so os dias com venda, em ordem
 */
public record VendasPeriodo(int quantidade, BigDecimal total, BigDecimal ticketMedio, List<Dia> porDia) {

    public record Dia(LocalDate data, int quantidade, BigDecimal total) {
    }

    public static VendasPeriodo de(List<Dia> porDia) {
        int quantidade = porDia.stream().mapToInt(Dia::quantidade).sum();
        BigDecimal total = Dinheiro.somar(porDia, Dia::total);
        return new VendasPeriodo(quantidade, total, quantidade == 0 ? Dinheiro.ZERO : Dinheiro.dividir(total, quantidade), porDia);
    }
}
