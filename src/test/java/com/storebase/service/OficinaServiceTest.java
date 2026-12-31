package com.storebase.service;

import com.storebase.model.Oficina.EntradaVeiculo;
import org.junit.jupiter.api.Test;
import java.time.LocalDate;
import static org.junit.jupiter.api.Assertions.*;

class OficinaServiceTest {
    private EntradaVeiculo entrada(String placa, Integer km, Integer ano) {
        return new EntradaVeiculo(1, placa, "  Fiat Uno  ", ano, km, "  ", null, 70000, true, null);
    }
    @Test void normalizaPlacaETextos() {
        var v = OficinaService.validar(entrada(" abc-1d23 ", 60000, 2020));
        assertEquals("ABC1D23", v.placa());
        assertEquals("Fiat Uno", v.marcaModelo());
        assertNull(v.observacoes());
        assertEquals("ABC1234", OficinaService.validar(entrada("ABC-1234", 0, null)).placa());
    }
    @Test void recusaPlacaAnoEHodometroInvalidos() {
        assertThrows(IllegalArgumentException.class, () -> OficinaService.validar(entrada("A123456", 100, 2020)));
        assertThrows(IllegalArgumentException.class, () -> OficinaService.validar(entrada("ABC1234", -1, 2020)));
        assertThrows(IllegalArgumentException.class, () -> OficinaService.validar(entrada("ABC1234", 100, LocalDate.now().getYear()+2)));
        assertThrows(IllegalArgumentException.class, () -> OficinaService.conferirKm(100, 99));
        assertThrows(IllegalArgumentException.class, () -> OficinaService.conferirKm(0, null));
        assertDoesNotThrow(() -> OficinaService.conferirKm(100, 100));
    }
}
