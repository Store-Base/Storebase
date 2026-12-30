package com.storebase.service;

import com.storebase.model.MultaFrota;
import com.storebase.model.MultaFrota.*;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MultaFrotaServiceTest {
    private static final LocalDate HOJE = LocalDate.of(2026, 12, 29);

    @Test
    void normalizaCamposEValidaDatasValores() {
        Entrada e = MultaFrotaService.validar(entrada(HOJE.minusDays(1), HOJE, HOJE.plusDays(7), new BigDecimal("123.4")), HOJE);
        assertEquals("ABC-123", e.autoInfracao());
        assertEquals("ÓRGÃO", e.orgao());
        assertEquals(new BigDecimal("123.40"), e.valor());
        assertNull(e.motoristaId());
        assertThrows(IllegalArgumentException.class, () -> MultaFrotaService.validar(entrada(HOJE.plusDays(1), null, null, BigDecimal.ONE), HOJE));
        assertThrows(IllegalArgumentException.class, () -> MultaFrotaService.validar(entrada(HOJE, HOJE.minusDays(1), null, BigDecimal.ONE), HOJE));
        assertThrows(IllegalArgumentException.class, () -> MultaFrotaService.validar(entrada(HOJE, null, HOJE.minusDays(1), BigDecimal.ONE), HOJE));
        assertThrows(IllegalArgumentException.class, () -> MultaFrotaService.validar(entrada(HOJE, null, null, BigDecimal.ZERO), HOJE));
        assertThrows(IllegalArgumentException.class, () -> MultaFrotaService.validar(entrada(HOJE, null, null, new BigDecimal("1.001")), HOJE));
    }

    @Test
    void prazoDeclaradoSemSuporSuspensaoPelaContestacao() {
        assertEquals(Prazo.VENCIDO, MultaFrotaService.prazo(HOJE.minusDays(1), true, HOJE));
        assertEquals(Prazo.PROXIMO, MultaFrotaService.prazo(HOJE, true, HOJE));
        assertEquals(Prazo.PROXIMO, MultaFrotaService.prazo(HOJE.plusDays(7), true, HOJE));
        assertEquals(Prazo.NO_PRAZO, MultaFrotaService.prazo(HOJE.plusDays(8), true, HOJE));
        assertEquals(Prazo.SEM_DATA, MultaFrotaService.prazo(null, true, HOJE));
        assertEquals(Prazo.ENCERRADO, MultaFrotaService.prazo(HOJE.minusDays(1), false, HOJE));
        Painel p = MultaFrotaService.resumir(List.of(multa(Situacao.PENDENTE, null),
                multa(Situacao.EM_CONTESTACAO, null), multa(Situacao.PAGA, LocalDateTime.now()),
                multa(Situacao.ANULADA, null)), HOJE);
        assertEquals(2, p.resumo().prazosVencidos());
        assertEquals(0, p.resumo().prazosProximos()); // duas datas na mesma multa não duplicam
        assertEquals(new BigDecimal("200.00"), p.resumo().valorEmAberto());
        assertEquals(new BigDecimal("80.00"), p.resumo().totalPago());
    }

    @Test
    void transicoesExigemMotivosRevisaoEValoresCoerentes() {
        MultaFrota pendente = multa(Situacao.PENDENTE, null);
        MultaFrota paga = multa(Situacao.PAGA, null);
        MultaFrota arquivada = multa(Situacao.PAGA, LocalDateTime.now());
        assertEquals(Acao.CONTESTADA, MultaFrotaService.validarAndamento(pendente, acao(Acao.CONTESTADA, "Protocolo externo", null), HOJE).acao());
        assertThrows(IllegalArgumentException.class, () -> MultaFrotaService.validarAndamento(pendente, acao(Acao.CONTESTADA, " ", null), HOJE));
        assertThrows(IllegalArgumentException.class, () -> MultaFrotaService.validarAndamento(pendente, acao(Acao.ARQUIVADA, "Guardar", null), HOJE));
        assertThrows(IllegalArgumentException.class, () -> MultaFrotaService.validarAndamento(pendente, acao(Acao.PAGAMENTO_REGISTRADO, null, null), HOJE));
        assertThrows(IllegalArgumentException.class, () -> MultaFrotaService.validarAndamento(paga, acao(Acao.PAGAMENTO_REGISTRADO, null, BigDecimal.ONE), HOJE));
        assertEquals(new BigDecimal("75.00"), MultaFrotaService.validarAndamento(pendente, acao(Acao.PAGAMENTO_REGISTRADO, null, new BigDecimal("75")), HOJE).valorPago());
        assertEquals(Acao.ARQUIVADA, MultaFrotaService.validarAndamento(paga, acao(Acao.ARQUIVADA, "Guardar", null), HOJE).acao());
        assertEquals(Acao.DESARQUIVADA, MultaFrotaService.validarAndamento(arquivada, acao(Acao.DESARQUIVADA, "Revisar", null), HOJE).acao());
        assertThrows(IllegalArgumentException.class, () -> MultaFrotaService.validarAndamento(arquivada, acao(Acao.ARQUIVADA, "Guardar", null), HOJE));
    }

    private static Entrada entrada(LocalDate infracao, LocalDate notificacao, LocalDate defesa, BigDecimal valor) {
        return new Entrada(1, null, " Órgão ", " abc-123 ", null, "Descrição", null, infracao, notificacao,
                defesa, null, valor, null, null, null);
    }

    private static MultaFrota multa(Situacao situacao, LocalDateTime arquivada) {
        boolean resolvida = situacao == Situacao.PAGA || situacao == Situacao.ANULADA;
        return new MultaFrota(1, 1, "ABC1D23", "1", null, null, "Órgão", "AUTO", null, "Descrição",
                null, HOJE.minusDays(10), HOJE.minusDays(5), HOJE.minusDays(1), HOJE,
                new BigDecimal("100.00"), null, null, situacao, resolvida ? HOJE : null,
                situacao == Situacao.PAGA ? new BigDecimal("80.00") : null, null, arquivada, 1);
    }

    private static Andamento acao(Acao acao, String motivo, BigDecimal valor) {
        return new Andamento(acao, HOJE, motivo, valor, null, 1);
    }
}
