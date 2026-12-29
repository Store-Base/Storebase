package com.storebase.service;

import com.storebase.model.SaidaVeiculo;
import com.storebase.model.SaidaVeiculo.*;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SaidaVeiculoServiceTest {
    private static final LocalDateTime AGORA = LocalDateTime.of(2026, 12, 29, 9, 0);

    @Test
    void validaEntradaEdicaoERetorno() {
        var e = SaidaVeiculoService.validar(new Entrada(1, 2, "  Centro  ", " Entrega ",
                AGORA.plusHours(3), 1000, Nivel.CHEIO, "  ", null), AGORA);
        assertEquals("Centro", e.destino());
        assertEquals("Entrega", e.finalidade());
        assertNull(e.avariasSaida());

        assertThrows(IllegalArgumentException.class, () -> SaidaVeiculoService.validar(
                new Entrada(1, 2, "", null, null, 1000, Nivel.CHEIO, null, null), AGORA));
        assertThrows(IllegalArgumentException.class, () -> SaidaVeiculoService.validar(
                new Entrada(1, 2, "Centro", null, AGORA.minusMinutes(1), 1000, Nivel.CHEIO, null, null), AGORA));
        assertThrows(IllegalArgumentException.class, () -> SaidaVeiculoService.validar(
                new Entrada(1, 2, "Centro", null, null, -1, Nivel.CHEIO, null, null), AGORA));

        // Em edição, mantém previsão já vencida se não foi alterada; bloqueia nova previsão no passado.
        LocalDateTime vencida = AGORA.minusHours(1);
        assertEquals(vencida, SaidaVeiculoService.validar(
                new Edicao("Centro", null, vencida, null, null, 1), AGORA.minusHours(2), AGORA, vencida).retornoPrevisto());
        assertThrows(IllegalArgumentException.class, () -> SaidaVeiculoService.validar(
                new Edicao("Centro", null, AGORA.minusMinutes(5), null, null, 1), AGORA.minusHours(2), AGORA, vencida));

        assertThrows(IllegalArgumentException.class, () -> SaidaVeiculoService.validar(
                new Retorno(999, Nivel.MEIO, null, null, 1), 1000));
        var r = SaidaVeiculoService.validar(new Retorno(1120, Nivel.MEIO, " Risco ", null, 1), 1000);
        assertEquals(1120, r.kmRetorno());
        assertEquals("Risco", r.avariasRetorno());
    }

    private SaidaVeiculo linha(Situacao situacao, LocalDateTime previsto, Integer kmRetorno, String avariasRetorno) {
        LocalDateTime retorno = situacao == Situacao.RETORNADA ? AGORA.minusMinutes(30) : null;
        Integer rodados = kmRetorno == null ? null : kmRetorno - 1000;
        return new SaidaVeiculo(1, 1, "ABC1D23", "F01", 1000, 1, "Motorista", situacao, "Destino",
                null, AGORA.minusHours(2), previsto, 1000, Nivel.CHEIO, null, retorno, kmRetorno,
                situacao == Situacao.RETORNADA ? Nivel.MEIO : null, avariasRetorno, rodados, null,
                situacao == Situacao.CANCELADA ? AGORA.minusMinutes(10) : null,
                situacao == Situacao.CANCELADA ? "Engano" : null, 1);
    }

    @Test
    void calculaPrazosDuracaoEResumo() {
        var atrasada = linha(Situacao.EM_VIAGEM, AGORA.minusMinutes(15), null, null);
        var noPrazo = linha(Situacao.EM_VIAGEM, AGORA.plusHours(1), null, null);
        var semPrevisao = linha(Situacao.EM_VIAGEM, null, null, null);
        var retornada = linha(Situacao.RETORNADA, AGORA.minusHours(1), 1180, "Amassado");
        var cancelada = linha(Situacao.CANCELADA, null, null, null);

        assertEquals(Prazo.ATRASADA, SaidaVeiculoService.prazo(atrasada, AGORA));
        assertEquals(Prazo.NO_PRAZO, SaidaVeiculoService.prazo(noPrazo, AGORA));
        assertEquals(Prazo.SEM_PREVISAO, SaidaVeiculoService.prazo(semPrevisao, AGORA));
        assertEquals(Prazo.ENCERRADA, SaidaVeiculoService.prazo(retornada, AGORA));

        var painel = SaidaVeiculoService.resumir(List.of(atrasada, noPrazo, semPrevisao, retornada, cancelada), AGORA);
        assertEquals(120, painel.registros().get(0).minutos());
        assertEquals(90, painel.registros().get(3).minutos());
        assertEquals(3, painel.resumo().emViagem());
        assertEquals(1, painel.resumo().atrasadas());
        assertEquals(1, painel.resumo().retornadas());
        assertEquals(180, painel.resumo().kmRodados());
        assertEquals(1, painel.resumo().comAvarias());
    }
}
