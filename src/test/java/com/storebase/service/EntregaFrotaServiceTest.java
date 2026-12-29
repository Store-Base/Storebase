package com.storebase.service;

import com.storebase.model.EntregaFrota;
import com.storebase.model.EntregaFrota.*;
import org.junit.jupiter.api.Test;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class EntregaFrotaServiceTest {
    private static final LocalDate HOJE = LocalDate.of(2026, 12, 29);

    @Test
    void validaProgramacaoEConservaVendaOpcional() {
        var e = EntregaFrotaService.validar(new Entrada(null, "  Cliente  ", " Rua A ", HOJE, " ", null));
        assertEquals("Cliente", e.destinatario());
        assertEquals("Rua A", e.endereco());
        assertNull(e.pedidoId());
        assertNull(e.observacoes());
        assertThrows(IllegalArgumentException.class, () -> EntregaFrotaService.validar(new Entrada(0, "Cliente", "Rua", HOJE, null, 1)));
        assertThrows(IllegalArgumentException.class, () -> EntregaFrotaService.validar(new Entrada(1, "", "Rua", HOJE, null, 1)));
        assertThrows(IllegalArgumentException.class, () -> EntregaFrotaService.validar(new Entrada(1, "Cliente", " ", HOJE, null, 1)));
        assertThrows(IllegalArgumentException.class, () -> EntregaFrotaService.validar(new Entrada(1, "Cliente", "Rua", null, null, 1)));
        assertThrows(IllegalArgumentException.class, () -> EntregaFrotaService.validar(new Entrada(null, "Cliente", "A".repeat(501), HOJE, null, 1)));
    }

    @Test
    void resumoNaoConsideraEntreguesECanceladasAtrasadas() {
        var p = EntregaFrotaService.resumir(List.of(entrega(Situacao.PROGRAMADA, HOJE.minusDays(1)),
                entrega(Situacao.EM_ROTA, HOJE), entrega(Situacao.FALHA, HOJE.minusDays(1)),
                entrega(Situacao.ENTREGUE, HOJE.minusDays(1)), entrega(Situacao.CANCELADA, HOJE.minusDays(1))), HOJE);
        assertEquals(2, p.resumo().atrasadas());
        assertEquals(1, p.resumo().programadas());
        assertEquals(1, p.resumo().emRota());
        assertEquals(1, p.resumo().entregues());
        assertEquals(1, p.resumo().falhas());
        assertEquals(1, p.resumo().canceladas());
    }

    private static EntregaFrota entrega(Situacao s, LocalDate prevista) {
        return new EntregaFrota(1, null, "Cliente", "Rua A", prevista, null, s, null, null, null,
                null, null, null, LocalDateTime.now(), false, 1);
    }
}
