package com.storebase.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** O tempo gasto numa ordem contra o previsto nos servicos dela. */
public record TempoOrdem(List<Apontamento> apontamentos, int gastoMinutos, int previstoMinutos, BigDecimal valorHora,
                         Integer meuApontamentoAberto) {

    /** @param fim nulo enquanto o relogio corre */
    public record Apontamento(int id, int usuarioId, String quem, LocalDateTime inicio, LocalDateTime fim,
                              String motivo, boolean concluiu, int minutos) {
    }

    public record Pausa(String motivo) {
    }
}
