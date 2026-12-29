package com.storebase.service;

import com.storebase.model.ManutencaoFrota;
import com.storebase.model.ManutencaoFrota.*;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ManutencaoFrotaServiceTest {
    private static final LocalDate HOJE = LocalDate.of(2026, 12, 28);

    private Entrada entrada(Situacao situacao, LocalDate prevista, Integer km, LocalDate inicio, LocalDate fim,
                            Integer realizado, String custo) {
        return new Entrada(1, Tipo.PREVENTIVA, situacao, " Troca de óleo ", null, prevista, km, inicio, fim,
                realizado, null, new BigDecimal(custo), null, null, null, null, 1);
    }

    @Test
    void validaEtapasDatasECustos() {
        var e = ManutencaoFrotaService.validar(entrada(Situacao.PROGRAMADA, null, 1500, null, null, null, "0"), HOJE);
        assertEquals("Troca de óleo", e.servico());
        assertThrows(IllegalArgumentException.class, () -> ManutencaoFrotaService.validar(
                entrada(Situacao.PROGRAMADA, null, null, null, null, null, "0"), HOJE));
        assertThrows(IllegalArgumentException.class, () -> ManutencaoFrotaService.validar(
                entrada(Situacao.EM_ANDAMENTO, null, null, HOJE.plusDays(1), null, null, "0"), HOJE));
        assertThrows(IllegalArgumentException.class, () -> ManutencaoFrotaService.validar(
                entrada(Situacao.EM_ANDAMENTO, null, null, HOJE, null, null, "10"), HOJE));
        assertThrows(IllegalArgumentException.class, () -> ManutencaoFrotaService.validar(
                entrada(Situacao.CONCLUIDA, null, null, HOJE, HOJE.minusDays(1), 1500, "10"), HOJE));
        assertThrows(IllegalArgumentException.class, () -> ManutencaoFrotaService.validar(
                entrada(Situacao.CONCLUIDA, null, null, HOJE, HOJE, 1500, "10.001"), HOJE));
        assertThrows(IllegalArgumentException.class, () -> ManutencaoFrotaService.validar(
                entrada(Situacao.CONCLUIDA, null, null, HOJE, HOJE, null, "10"), HOJE));
        assertEquals(new BigDecimal("10.00"), ManutencaoFrotaService.validar(
                entrada(Situacao.CONCLUIDA, null, null, HOJE, HOJE, 1500, "10"), HOJE).pecas());
    }

    private ManutencaoFrota linha(Situacao situacao, LocalDate data, Integer km, int custo) {
        var valor = BigDecimal.valueOf(custo);
        return new ManutencaoFrota(1, 1, "ABC1234", "F1", 1000, true, Tipo.PREVENTIVA, situacao, "Serviço",
                null, data, km, null, null, null, null, valor, BigDecimal.ZERO, BigDecimal.ZERO,
                valor, null, null, null, null, 1);
    }

    @Test
    void prazoUsaPrimeiroLimiteDeDataOuKm() {
        assertEquals(Prazo.VENCIDA, ManutencaoFrotaService.prazo(linha(Situacao.PROGRAMADA, HOJE.plusDays(60), 1000, 0), HOJE));
        assertEquals(Prazo.VENCIDA, ManutencaoFrotaService.prazo(linha(Situacao.PROGRAMADA, HOJE, null, 0), HOJE));
        assertEquals(Prazo.PROXIMA, ManutencaoFrotaService.prazo(linha(Situacao.EM_ANDAMENTO, HOJE.plusDays(30), 2000, 0), HOJE));
        assertEquals(Prazo.PROXIMA, ManutencaoFrotaService.prazo(linha(Situacao.PROGRAMADA, null, 1500, 0), HOJE));
        assertEquals(Prazo.NO_PRAZO, ManutencaoFrotaService.prazo(linha(Situacao.PROGRAMADA, HOJE.plusDays(31), 1501, 0), HOJE));
        assertEquals(Prazo.SEM_PRAZO, ManutencaoFrotaService.prazo(linha(Situacao.EM_ANDAMENTO, null, null, 0), HOJE));
        assertEquals(Prazo.ENCERRADA, ManutencaoFrotaService.prazo(linha(Situacao.CONCLUIDA, HOJE, 1000, 0), HOJE));
    }

    @Test
    void somaSomenteConcluidas() {
        var r = ManutencaoFrotaService.resumir(List.of(linha(Situacao.PROGRAMADA, HOJE, 1000, 0),
                linha(Situacao.EM_ANDAMENTO, HOJE.plusDays(10), 1500, 0), linha(Situacao.CONCLUIDA, null, null, 100),
                linha(Situacao.CANCELADA, HOJE, null, 500)), HOJE).resumo();
        assertEquals(1, r.programadas());
        assertEquals(1, r.emAndamento());
        assertEquals(1, r.vencidas());
        assertEquals(1, r.proximas());
        assertEquals(1, r.concluidas());
        assertEquals(new BigDecimal("100.00"), r.total());
    }
}
