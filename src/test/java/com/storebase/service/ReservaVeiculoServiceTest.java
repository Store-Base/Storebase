package com.storebase.service;

import com.storebase.model.ReservaVeiculo;
import com.storebase.model.ReservaVeiculo.*;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ReservaVeiculoServiceTest {
    private static final LocalDateTime AGORA = LocalDateTime.of(2026, 12, 29, 9, 0);

    private Entrada entrada(LocalDateTime inicio, LocalDateTime fim) {
        return new Entrada(1, 2, 3, inicio, fim, "  Centro  ", " ", null);
    }

    @Test
    void validaIntervaloETextoEPermiteReagendar() {
        var e = ReservaVeiculoService.validar(entrada(AGORA.plusHours(1), AGORA.plusHours(2)), AGORA, null);
        assertEquals("Centro", e.destino());
        assertNull(e.finalidade());
        assertThrows(IllegalArgumentException.class,
                () -> ReservaVeiculoService.validar(entrada(AGORA.minusMinutes(1), AGORA.plusHours(2)), AGORA, null));
        assertThrows(IllegalArgumentException.class,
                () -> ReservaVeiculoService.validar(entrada(AGORA.plusHours(2), AGORA.plusHours(2)), AGORA, null));
        assertThrows(IllegalArgumentException.class,
                () -> ReservaVeiculoService.validar(entrada(AGORA.plusHours(1), AGORA.plusYears(2)), AGORA, null));
        LocalDateTime anterior = AGORA.minusMinutes(5);
        assertEquals(anterior, ReservaVeiculoService.validar(entrada(anterior, AGORA.plusHours(1)), AGORA, anterior).inicio());
    }

    private ReservaVeiculo reserva(Situacao situacao, LocalDateTime inicio, LocalDateTime fim) {
        return new ReservaVeiculo(1, 1, "ABC1D23", "F01", 2, "Motorista", 3, "Solicitante", inicio, fim,
                "Centro", null, null, situacao, null, null, AGORA.minusDays(1), null, null, 1);
    }

    @Test
    void calculaPrazosComIntervaloSemiaberto() {
        var futura = reserva(Situacao.AGENDADA, AGORA.plusMinutes(1), AGORA.plusHours(1));
        var vigente = reserva(Situacao.AGENDADA, AGORA, AGORA.plusHours(1));
        var vencida = reserva(Situacao.AGENDADA, AGORA.minusHours(1), AGORA);
        var cancelada = reserva(Situacao.CANCELADA, AGORA.minusHours(1), AGORA.plusHours(1));
        var utilizada = reserva(Situacao.UTILIZADA, AGORA.minusHours(1), AGORA.plusHours(1));
        var p = ReservaVeiculoService.resumir(List.of(futura, vigente, vencida, cancelada, utilizada), AGORA);
        assertEquals(Prazo.FUTURA, p.registros().get(0).prazo());
        assertEquals(Prazo.EM_HORARIO, p.registros().get(1).prazo());
        assertEquals(Prazo.VENCIDA, p.registros().get(2).prazo());
        assertEquals(Prazo.ENCERRADA, p.registros().get(3).prazo());
        assertEquals(new Resumo(1,1,1,1,1), p.resumo());
    }

    @Test
    void saidaSoUtilizaReservaVigenteComMesmosRecursos() {
        var r = reserva(Situacao.AGENDADA, AGORA, AGORA.plusHours(1));
        assertEquals(r.fim(), SaidaVeiculoService.conferirReserva(r, 1, 2, AGORA, null));
        assertEquals(AGORA.plusMinutes(5),
                SaidaVeiculoService.conferirReserva(r, 1, 2, AGORA, AGORA.plusMinutes(5)));
        assertThrows(IllegalArgumentException.class, () -> SaidaVeiculoService.conferirReserva(r, 1, 2, r.fim(), null));
        assertThrows(IllegalArgumentException.class, () -> SaidaVeiculoService.conferirReserva(r, 1, 3, AGORA, null));
        assertThrows(IllegalArgumentException.class, () -> SaidaVeiculoService.conferirReserva(r, 1, 2, AGORA.minusSeconds(1), null));
        assertThrows(IllegalArgumentException.class,
                () -> SaidaVeiculoService.conferirReserva(r, 1, 2, AGORA, r.fim().plusSeconds(1)));
    }
}
