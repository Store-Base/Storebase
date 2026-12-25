package com.storebase.service;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class LeitorOfxTest {

    @Test
    void leOFormatoAntigoComAcentoEVirgula() {
        String texto = "OFXHEADER:100\nCHARSET:1252\n<OFX>\n<ACCTID>123-4\n<BANKTRANLIST>\n<STMTTRN>\n"
                + "<DTPOSTED>20260105100000[-3:BRT]\n<TRNAMT>-12,30\n<MEMO>Tarifa manutenção\n"
                + "<STMTTRN>\n<DTPOSTED>20260105\n<TRNAMT>-12,30\n<MEMO>Tarifa manutenção\n</BANKTRANLIST>\n"
                + "<LEDGERBAL><BALAMT>1000.00<DTASOF>20260106</LEDGERBAL>\n</OFX>";

        var arquivo = LeitorOfx.ler(texto.getBytes(Charset.forName("windows-1252")));

        assertEquals(2, arquivo.transacoes().size());
        var primeira = arquivo.transacoes().get(0);
        assertEquals(LocalDate.of(2026, 1, 5), primeira.data());
        assertEquals(new BigDecimal("-12.30"), primeira.valor());
        assertEquals("Tarifa manutenção", primeira.historico());
        // Sem numero do banco, dois lancamentos iguais continuam sendo dois.
        assertNotEquals(primeira.identificador(), arquivo.transacoes().get(1).identificador());
        assertEquals(new BigDecimal("1000.00"), arquivo.saldo());
        assertEquals("123-4", arquivo.conta());
    }

    @Test
    void leXmlERecusaOQueNaoEOfx() {
        String xml = "<?xml version=\"1.0\" encoding=\"UTF-8\"?><OFX><BANKTRANLIST><STMTTRN>"
                + "<DTPOSTED>20260210</DTPOSTED><TRNAMT>50.00</TRNAMT><FITID>X1</FITID><NAME>José</NAME>"
                + "<MEMO>PIX &amp; troco</MEMO></STMTTRN></BANKTRANLIST></OFX>";

        var t = LeitorOfx.ler(xml.getBytes(StandardCharsets.UTF_8)).transacoes().get(0);

        assertEquals("2026-02-10:X1", t.identificador());
        assertEquals("José - PIX & troco", t.historico());
        assertThrows(IllegalArgumentException.class, () -> LeitorOfx.ler("data;valor".getBytes()));
        assertThrows(IllegalArgumentException.class, () -> LeitorOfx.ler("<OFX></OFX>".getBytes()));
    }
}
