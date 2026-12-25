package com.storebase.service;

import com.storebase.repository.PlanilhaRepository.Gravada;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlanilhaServiceTest {

    private static final LocalDateTime AGORA = LocalDateTime.of(2026, 3, 10, 21, 0);

    private static Gravada gravada(String frequencia, LocalDateTime tentativa, LocalDateTime envio) {
        return new Gravada(new byte[1], null, true, true, false, 12, frequencia, 20, tentativa, envio, null);
    }

    @Test
    void manualNuncaSaiSozinho() {
        assertFalse(PlanilhaService.venceu(gravada("MANUAL", null, null), AGORA));
    }

    @Test
    void deHoraEmHoraContaDaUltimaTentativa() {
        assertTrue(PlanilhaService.venceu(gravada("HORA", null, null), AGORA));
        assertFalse(PlanilhaService.venceu(gravada("HORA", AGORA.minusMinutes(59), null), AGORA));
        assertTrue(PlanilhaService.venceu(gravada("HORA", AGORA.minusHours(1), null), AGORA));
    }

    @Test
    void porDiaSaiUmaVezDepoisDaHora() {
        assertFalse(PlanilhaService.venceu(gravada("DIA", null, null), AGORA.withHour(19)));
        assertTrue(PlanilhaService.venceu(gravada("DIA", null, null), AGORA));
        LocalDateTime hoje = AGORA.withHour(20).withMinute(1);
        assertFalse(PlanilhaService.venceu(gravada("DIA", hoje, hoje), AGORA));
        // Falhou ha pouco: espera uma hora.
        assertFalse(PlanilhaService.venceu(gravada("DIA", AGORA.minusMinutes(5), null), AGORA));
        assertTrue(PlanilhaService.venceu(gravada("DIA", AGORA.minusHours(1), null), AGORA.plusMinutes(1)));
    }

    @Test
    void chaveRealOuTortaEhRecusada() {
        for (String chave : new String[]{"sk_live_1234567890abc", "rk_live_1234567890abc", "pk_test_1234567890abc", "qualquer"}) {
            assertThrows(IllegalArgumentException.class, () -> StripeService.conferirFormato(chave));
        }
        StripeService.conferirFormato("sk_test_1234567890abc");
        StripeService.conferirFormato("rk_test_1234567890abc");
    }
}
