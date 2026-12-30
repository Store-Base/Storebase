package com.storebase.service;

import com.storebase.model.Locacao;
import com.storebase.model.Locacao.*;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class LocacaoServiceTest {
    private static final LocalDate HOJE = LocalDate.of(2026, 12, 30);

    @Test void periodoNaoPermiteDiariaZeroDatasPassadasOuPeriodoAbusivo() {
        assertThrows(IllegalArgumentException.class, () -> LocacaoService.conferirPeriodo(HOJE, HOJE, HOJE));
        assertThrows(IllegalArgumentException.class, () -> LocacaoService.conferirPeriodo(HOJE.minusDays(1), HOJE, HOJE));
        assertThrows(IllegalArgumentException.class, () -> LocacaoService.conferirPeriodo(HOJE, HOJE.plusDays(3661), HOJE));
        assertDoesNotThrow(() -> LocacaoService.conferirPeriodo(HOJE, HOJE.plusDays(1), HOJE));
    }

    @Test void precosECodigoNormalizadosSemArredondamentoSilencioso() {
        var item = LocacaoService.validarItem(new EntradaItem("  loc-1 ", " Cadeira ", null, null,
                new BigDecimal("35.2"), true, null));
        assertEquals("LOC-1", item.codigo());
        assertEquals("Cadeira", item.nome());
        assertEquals(new BigDecimal("35.20"), item.diaria());
        assertEquals(new BigDecimal("0.00"), LocacaoService.valor(null, false));
        assertThrows(IllegalArgumentException.class, () -> LocacaoService.valor(new BigDecimal("1.001"), true));
        assertThrows(IllegalArgumentException.class, () -> LocacaoService.valor(new BigDecimal("-1"), false));
        assertThrows(IllegalArgumentException.class, () -> LocacaoService.valor(new BigDecimal("0"), true));
    }

    @Test void resumoDistingueAtrasoEReservaExpiradaSemReceitaFicticia() {
        var painel = LocacaoService.resumir(List.of(registro(1, Situacao.RESERVADA, HOJE),
                registro(2, Situacao.RETIRADA, HOJE), registro(3, Situacao.RESERVADA, HOJE.plusDays(2)),
                registro(4, Situacao.DEVOLVIDA, HOJE), registro(5, Situacao.CANCELADA, HOJE)), HOJE);
        assertTrue(painel.registros().get(0).reservaExpirada());
        assertTrue(painel.registros().get(1).atrasada());
        assertEquals(2, painel.resumo().reservadas());
        assertEquals(1, painel.resumo().atrasadas());
        assertEquals(1, painel.resumo().expiradas());
        assertEquals(1, painel.resumo().devolvidas());
        assertEquals(1, painel.resumo().canceladas());
        assertEquals(new BigDecimal("50.00"), painel.resumo().valorPrevistoEmAberto());
    }

    private Locacao registro(int id, Situacao situacao, LocalDate fim) {
        return new Locacao(id, 1, 1, "LOC-1", "Item", "Cliente", fim.minusDays(1), fim, new BigDecimal("25.00"),
                BigDecimal.ZERO, new BigDecimal("25.00"), null, situacao, null, null, BigDecimal.ZERO, null, 1);
    }
}
