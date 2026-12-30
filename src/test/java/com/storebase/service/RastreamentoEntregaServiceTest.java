package com.storebase.service;

import com.storebase.model.RastreamentoEntrega.*;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import static org.junit.jupiter.api.Assertions.*;

class RastreamentoEntregaServiceTest {
    private Entrada entrada(String uf, String cidade, String lat, String lon, Fonte fonte) {
        return new Entrada(Etapa.EM_TRANSITO, uf, cidade, lat == null ? null : new BigDecimal(lat),
                lon == null ? null : new BigDecimal(lon), fonte, "  nota interna ", 2);
    }

    @Test
    void validaUfCoordenadasEFonte() {
        var e = RastreamentoEntregaService.validar(entrada(" pr ", " Londrina ", null, null, Fonte.MANUAL));
        assertEquals("PR", e.uf());
        assertEquals("Londrina", e.cidade());
        assertEquals("nota interna", e.observacoes());
        assertEquals(new BigDecimal("-23.300000"), RastreamentoEntregaService.validar(
                entrada("PR", "Cidade", "-23.3", "-51.15", Fonte.DISPOSITIVO)).latitude());
        assertThrows(IllegalArgumentException.class, () -> RastreamentoEntregaService.validar(entrada("XX", "Cidade", null, null, Fonte.MANUAL)));
        assertThrows(IllegalArgumentException.class, () -> RastreamentoEntregaService.validar(entrada("PR", "", null, null, Fonte.MANUAL)));
        assertThrows(IllegalArgumentException.class, () -> RastreamentoEntregaService.validar(entrada("PR", "Cidade", "0", null, Fonte.MANUAL)));
        assertThrows(IllegalArgumentException.class, () -> RastreamentoEntregaService.validar(entrada("PR", "Cidade", "91", "0", Fonte.MANUAL)));
        assertThrows(IllegalArgumentException.class, () -> RastreamentoEntregaService.validar(entrada("PR", "Cidade", "0.0000001", "0", Fonte.MANUAL)));
        assertThrows(IllegalArgumentException.class, () -> RastreamentoEntregaService.validar(entrada("PR", "Cidade", null, null, Fonte.DISPOSITIVO)));
    }

    @Test
    void tokensOpacosNaoSeRepetemENaoSaoHashesPersistidos() {
        String a = TokensRastreamento.novo(), b = TokensRastreamento.novo();
        assertTrue(TokensRastreamento.valido(a));
        assertTrue(TokensRastreamento.valido(b));
        assertNotEquals(a, b);
        assertEquals(64, TokensRastreamento.hash(a).length());
        assertNotEquals(a, TokensRastreamento.hash(a));
        assertFalse(TokensRastreamento.valido(a + "a"));
        assertFalse(TokensRastreamento.valido(null));
        assertFalse(TokensRastreamento.valido("a".repeat(42) + "="));
    }
}
