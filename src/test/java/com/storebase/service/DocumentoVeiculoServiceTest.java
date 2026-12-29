package com.storebase.service;

import com.storebase.model.DocumentoVeiculo;
import com.storebase.model.DocumentoVeiculo.*;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DocumentoVeiculoServiceTest {
    private static final LocalDate HOJE = LocalDate.of(2026, 12, 28);

    private Entrada entrada(Tipo tipo, String nome, Situacao s, Pagamento p, LocalDate emissao, LocalDate vencimento, String link) {
        return new Entrada(1, tipo, nome, s, p, null, emissao, vencimento, link, null, 1);
    }

    @Test
    void validaDatasLinksENaoAplicavel() {
        var e = DocumentoVeiculoService.validar(entrada(Tipo.CRLV, "Outro", Situacao.REGISTRADO, Pagamento.PAGO,
                HOJE, HOJE.plusDays(30), "https://example.com/a.pdf"), HOJE);
        assertEquals("CRLV", e.nome());
        assertThrows(IllegalArgumentException.class, () -> DocumentoVeiculoService.validar(
                entrada(Tipo.OUTRO, "", Situacao.PENDENTE, Pagamento.NAO_INFORMADO, null, null, null), HOJE));
        assertThrows(IllegalArgumentException.class, () -> DocumentoVeiculoService.validar(
                entrada(Tipo.SEGURO, null, Situacao.REGISTRADO, Pagamento.PAGO, HOJE, HOJE.minusDays(1), null), HOJE));
        for (String link : List.of("javascript:alert(1)", "https://user:pass@example.com", "http://example.com", "https:///path"))
            assertThrows(IllegalArgumentException.class, () -> DocumentoVeiculoService.validar(
                    entrada(Tipo.CRLV, null, Situacao.REGISTRADO, Pagamento.PAGO, HOJE, HOJE, link), HOJE));
        assertThrows(IllegalArgumentException.class, () -> DocumentoVeiculoService.validar(
                entrada(Tipo.EXTINTOR, null, Situacao.NAO_APLICAVEL, Pagamento.PENDENTE, null, null, null), HOJE));
        assertEquals(Situacao.NAO_APLICAVEL, DocumentoVeiculoService.validar(
                entrada(Tipo.EXTINTOR, null, Situacao.NAO_APLICAVEL, Pagamento.NAO_APLICAVEL, null, null, null), HOJE).situacao());
    }

    private DocumentoVeiculo linha(LocalDate vencimento, Situacao situacao, boolean arquivado) {
        return new DocumentoVeiculo(1, 1, "ABC1234", "F1", true, Tipo.CRLV, "CRLV", situacao,
                situacao == Situacao.NAO_APLICAVEL ? Pagamento.NAO_APLICAVEL : Pagamento.PENDENTE, null, null,
                vencimento, null, null, arquivado ? LocalDateTime.now() : null, null, null, 1);
    }

    @Test
    void calculaDiasEClassificaLimites() {
        var vencido = DocumentoVeiculoService.item(linha(HOJE.minusDays(1), Situacao.REGISTRADO, false), HOJE, 30);
        assertEquals(Prazo.VENCIDO, vencido.prazo());
        assertEquals(-1L, vencido.diasRestantes());
        assertEquals(Prazo.VENCE_HOJE, DocumentoVeiculoService.item(linha(HOJE, Situacao.REGISTRADO, false), HOJE, 30).prazo());
        assertEquals(Prazo.A_VENCER, DocumentoVeiculoService.item(linha(HOJE.plusDays(30), Situacao.REGISTRADO, false), HOJE, 30).prazo());
        assertEquals(Prazo.EM_DIA, DocumentoVeiculoService.item(linha(HOJE.plusDays(31), Situacao.REGISTRADO, false), HOJE, 30).prazo());
        assertEquals(Prazo.SEM_DATA, DocumentoVeiculoService.item(linha(null, Situacao.PENDENTE, false), HOJE, 30).prazo());
    }

    @Test
    void excluiArquivadosDosIndicadores() {
        var r = DocumentoVeiculoService.resumir(List.of(linha(HOJE.minusDays(1), Situacao.REGISTRADO, true),
                linha(HOJE, Situacao.REGISTRADO, false), linha(HOJE.plusDays(1), Situacao.PENDENTE, false),
                linha(null, Situacao.NAO_APLICAVEL, false)), HOJE, 30).resumo();
        assertEquals(3, r.atuais());
        assertEquals(0, r.vencidos());
        assertEquals(1, r.vencemHoje());
        assertEquals(1, r.aVencer());
        assertEquals(1, r.registroPendente());
        assertEquals(2, r.pagamentoPendente());
        assertEquals(1, r.naoAplicaveis());
    }
}
