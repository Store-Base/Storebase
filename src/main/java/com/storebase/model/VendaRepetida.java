package com.storebase.model;

import com.storebase.util.Qtd;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * O que um cliente compra de tempos em tempos. Nada e vendido sozinho: o pedido abre preenchido e alguem confirma.
 *
 * @param diaBase o dia do mes escolhido, usado quando a repeticao e em meses
 */
public record VendaRepetida(int id, int clienteId, String clienteNome, String nome, Unidade unidade, int intervalo,
                            LocalDate proximaData, int diaBase, String observacoes,
                            boolean ativa, Integer ultimaVendaId, List<Item> itens) {

    public enum Unidade { DIAS, SEMANAS, MESES }

    public record Item(int produtoId, String nome, @Qtd BigDecimal quantidade) {
    }

    /** A data seguinte a uma que ja era esperada. */
    public LocalDate depoisDe(LocalDate data) {
        return switch (unidade) {
            case DIAS -> data.plusDays(intervalo);
            case SEMANAS -> data.plusWeeks(intervalo);
            case MESES -> {
                LocalDate mes = data.plusMonths(intervalo);
                yield mes.withDayOfMonth(Math.min(diaBase, mes.lengthOfMonth()));
            }
        };
    }
}
