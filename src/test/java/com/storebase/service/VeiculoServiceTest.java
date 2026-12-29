package com.storebase.service;

import com.storebase.model.Veiculo;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

class VeiculoServiceTest {
    private static Veiculo entrada(String placa, String chassi, Integer km, Integer anoModelo) {
        return new Veiculo(999, placa, " fro-01 ", "Automóvel", "Teste", 2020, anoModelo,
                chassi, "  ", "  Pátio  ", null, null, null, null, km, Veiculo.Situacao.DISPONIVEL, null, 5);
    }

    @Test
    void normalizaIdentificadoresSemAceitarIdDoCadastro() {
        Veiculo v = VeiculoService.validar(null, entrada(" abc-1234 ", "9bwzzz377vt004251", 0, 2021));
        assertNull(v.id());
        assertNull(v.revisao());
        assertNull(v.renavam());
        assertEquals("ABC1234", v.placa());
        assertEquals("FRO-01", v.numeroFrota());
        assertEquals("9BWZZZ377VT004251", v.chassi());
        assertEquals("Pátio", v.localizacao());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "1234567", "AZ-1234", "ABD12F3", "ABC12345", "ABC1DE3"})
    void recusaPlacaInvalida(String placa) {
        assertThrows(IllegalArgumentException.class, () -> VeiculoService.validar(null, entrada(placa, null, 1, null)));
    }

    @Test
    void recusaChassiKmOuModeloInvalidos() {
        assertThrows(IllegalArgumentException.class, () -> VeiculoService.validar(null, entrada("ABC1D23", "123", 1, null)));
        assertThrows(IllegalArgumentException.class, () -> VeiculoService.validar(null, entrada("ABC1D23", null, -1, null)));
        assertThrows(IllegalArgumentException.class, () -> VeiculoService.validar(null, entrada("ABC1D23", null, 1, 2019)));
    }
}
