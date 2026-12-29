package com.storebase.service;

import com.storebase.model.Abastecimento;
import com.storebase.model.Abastecimento.Entrada;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AbastecimentoServiceTest {
    private static final LocalDate DIA = LocalDate.of(2026, 1, 1);

    private Abastecimento linha(int id, int dias, int km, int litros, boolean cheio, boolean cancelado) {
        return new Abastecimento(id, 1, null, null, DIA.plusDays(dias), km, "DIESEL",
                BigDecimal.valueOf(litros), BigDecimal.valueOf(6), BigDecimal.valueOf(litros * 6L),
                cheio, "Posto", null, null, cancelado ? LocalDateTime.now() : null, null);
    }

    @Test
    void medeConsumoPonderadoComParciaisEAncoraAnteriorAoPeriodo() {
        var r = AbastecimentoService.calcular(List.of(
                linha(1, 0, 1000, 80, true, false),
                linha(2, 1, 1100, 20, false, false),
                linha(3, 2, 1200, 400, true, true),
                linha(4, 3, 1400, 30, true, false),
                linha(5, 4, 1600, 40, true, false),
                linha(6, 5, 1700, 15, false, false)), DIA.plusDays(2), DIA.plusDays(5));
        assertEquals(3, r.resumo().quantidade());
        assertEquals(4, r.registros().size());
        assertEquals(0, BigDecimal.valueOf(85).compareTo(r.resumo().litros()));
        assertEquals(0, BigDecimal.valueOf(510).compareTo(r.resumo().gasto()));
        assertEquals(2, r.resumo().ciclos());
        assertEquals(600, r.resumo().kmMedidos());
        assertEquals(0, BigDecimal.valueOf(90).compareTo(r.resumo().litrosMedidos()));
        assertEquals(new BigDecimal("6.67"), r.resumo().kmPorLitro());
        assertEquals(new BigDecimal("0.90"), r.resumo().custoPorKm());
    }

    @Test
    void naoInventaConsumoSemCicloEAcumulaLitrosComKmIgual() {
        var a = linha(1, 0, 1000, 50, true, false);
        var b = linha(2, 1, 1000, 10, true, false);
        assertNull(AbastecimentoService.calcular(List.of(a,b), DIA, DIA.plusDays(1)).resumo().kmPorLitro());
        var r = AbastecimentoService.calcular(List.of(a,b,linha(3,2,1200,30,true,false)), DIA, DIA.plusDays(2));
        assertEquals(new BigDecimal("5.00"), r.resumo().kmPorLitro());
        assertEquals(1, r.resumo().ciclos());
    }

    private Entrada entrada(String litros, String preco, LocalDate data) {
        return new Entrada(1, null, data, 100, " Diesel ", new BigDecimal(litros), new BigDecimal(preco),
                true, " Posto ", null, null);
    }

    @Test
    void validaFracoesEData() {
        var e = AbastecimentoService.validar(entrada("40.125", "6.1234", DIA));
        assertEquals("DIESEL", e.combustivel());
        assertEquals(new BigDecimal("40.125"), e.litros());
        assertEquals("Posto", e.posto());
        assertThrows(IllegalArgumentException.class, () -> AbastecimentoService.validar(entrada("0", "6.00", DIA)));
        assertThrows(IllegalArgumentException.class, () -> AbastecimentoService.validar(entrada("1.0001", "6.00", DIA)));
        assertThrows(IllegalArgumentException.class, () -> AbastecimentoService.validar(entrada("1", "6.00001", DIA)));
        assertThrows(IllegalArgumentException.class, () -> AbastecimentoService.validar(entrada("1", "6.00", LocalDate.now().plusDays(1))));
    }
}
