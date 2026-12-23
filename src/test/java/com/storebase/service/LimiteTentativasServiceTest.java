package com.storebase.service;

import com.storebase.exception.MuitasTentativasException;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** T29: cinco erros seguidos bloqueiam o login por alguns minutos. */
class LimiteTentativasServiceTest {

    private Instant agora = Instant.parse("2026-12-23T12:00:00Z");

    private final LimiteTentativasService limite = new LimiteTentativasService(new Clock() {
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zona) { return this; }
        @Override public Instant instant() { return agora; }
    });

    @Test
    void sextaTentativaERecusadaComOTempoQueFalta() {
        errar("ana", 5);
        agora = agora.plusSeconds(90);

        var erro = assertThrows(MuitasTentativasException.class, () -> limite.registrar("ana"));
        assertEquals(Duration.ofSeconds(210), erro.getEspera());
        assertEquals("Muitas tentativas seguidas. Tente de novo em 4 minutos.", erro.getMessage());
    }

    @Test
    void insistirNaoAumentaOBloqueio() {
        errar("ana", 5);
        agora = agora.plus(Duration.ofMinutes(4));
        assertThrows(MuitasTentativasException.class, () -> limite.registrar("ana"));

        agora = agora.plus(Duration.ofMinutes(1));
        assertDoesNotThrow(() -> errar("ana", 5));
    }

    @Test
    void maiusculasEEspacosNaoDriblamOLimite() {
        errar("ana", 5);
        assertThrows(MuitasTentativasException.class, () -> limite.registrar(" ANA "));
    }

    @Test
    void acertarZeraEOutroLoginNaoEAfetado() {
        errar("ana", 4);
        limite.limpar("ana");
        assertDoesNotThrow(() -> errar("ana", 5));
        assertDoesNotThrow(() -> limite.registrar("bia"));
    }

    private void errar(String login, int vezes) {
        for (int i = 0; i < vezes; i++) {
            limite.registrar(login);
        }
    }
}
