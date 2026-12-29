package com.storebase.service;

import com.storebase.model.PosicaoFrota.Entrada;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import static org.junit.jupiter.api.Assertions.*;

class PosicaoFrotaServiceTest {
    private Entrada entrada(String uf, String cidade, String lat, String lon) {
        return new Entrada(1, uf, cidade, null, lat == null ? null : new BigDecimal(lat),
                lon == null ? null : new BigDecimal(lon), null);
    }

    @Test
    void normalizaUfECidadeEPermiteSemCoordenadas() {
        var e = PosicaoFrotaService.validar(entrada(" pr ", " Londrina ", null, null));
        assertEquals("PR", e.uf());
        assertEquals("Londrina", e.cidade());
        assertNull(e.latitude());
    }

    @Test
    void validaCoordenadasEmParEPrecisao() {
        var e = PosicaoFrotaService.validar(entrada("PR", "Londrina", "-23.3", "-51.15"));
        assertEquals(new BigDecimal("-23.300000"), e.latitude());
        assertThrows(IllegalArgumentException.class, () -> PosicaoFrotaService.validar(entrada("PR", "Cidade", "0", null)));
        assertThrows(IllegalArgumentException.class, () -> PosicaoFrotaService.validar(entrada("PR", "Cidade", "91", "-51")));
        assertThrows(IllegalArgumentException.class, () -> PosicaoFrotaService.validar(entrada("PR", "Cidade", "-23", "-181")));
        assertThrows(IllegalArgumentException.class, () -> PosicaoFrotaService.validar(entrada("PR", "Cidade", "-23.0000001", "-51")));
        assertThrows(IllegalArgumentException.class, () -> PosicaoFrotaService.validar(entrada("XX", "Cidade", null, null)));
        assertThrows(IllegalArgumentException.class, () -> PosicaoFrotaService.validar(entrada("PR", "", null, null)));
    }
}
