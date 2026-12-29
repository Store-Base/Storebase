package com.storebase.service;

import com.storebase.model.CustoVeiculo.*;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CustoVeiculoServiceTest {
    private static final LocalDate HOJE = LocalDate.of(2026, 12, 29);

    @Test
    void validaCodigoFipeEMoedaDaBrasilApi() {
        assertEquals("001004-9", CustoVeiculoService.normalizarCodigoFipe("0010049", true));
        assertEquals("001004-9", CustoVeiculoService.normalizarCodigoFipe(" 001004-9 ", false));
        assertNull(CustoVeiculoService.normalizarCodigoFipe("  ", false));
        assertThrows(IllegalArgumentException.class, () -> CustoVeiculoService.normalizarCodigoFipe("", true));
        assertThrows(IllegalArgumentException.class, () -> CustoVeiculoService.normalizarCodigoFipe("ABC-1", false));

        var e = CustoVeiculoService.validarFipe(new EntradaFipe(1, "0033677", " dezembro de 2026 ",
                HOJE, new BigDecimal("57839"), OrigemFipe.BRASILAPI, " "), HOJE);
        assertEquals("003367-7", e.codigoFipe());
        assertEquals("dezembro de 2026", e.mesReferencia());
        assertEquals(new BigDecimal("57839.00"), e.valor());

        assertThrows(IllegalArgumentException.class, () -> CustoVeiculoService.validarFipe(
                new EntradaFipe(1, null, "dez/2026", HOJE, new BigDecimal("50000"), OrigemFipe.BRASILAPI, null), HOJE));
        assertThrows(IllegalArgumentException.class, () -> CustoVeiculoService.validarFipe(
                new EntradaFipe(1, null, "dez/2026", HOJE.plusDays(1), new BigDecimal("50000"), OrigemFipe.MANUAL, null), HOJE));

        var json = new ObjectMapper().readTree("""
                [
                  {"valor":"R$ 54.100,00","marca":"Fiat","modelo":"Fiorino 1.4","anoModelo":2022,"combustivel":"Flex","codigoFipe":"001004-9","mesReferencia":"dezembro de 2026 "},
                  {"valor":"R$ 61.250,50","marca":"Fiat","modelo":"Fiorino 1.4","ano_modelo":2024,"combustivel":"Flex","codigo_fipe":"001004-9","mes_referencia":"dezembro de 2026 "}
                ]
                """);
        var cotacoes = CustoVeiculoService.lerCotacoesFipe(json, "001004-9", 2022);
        assertEquals(2, cotacoes.size());
        assertEquals(2022, cotacoes.get(0).anoModelo());
        assertEquals(new BigDecimal("54100.00"), cotacoes.get(0).valor());
        assertEquals("dezembro de 2026", cotacoes.get(0).mesReferencia());
    }

    @Test
    void consolidaRankingEvolucaoKmSemDobrarEDesvalorizacaoFipeSeparada() {
        var v1 = new VeiculoOpcao(1, "AAA1A11", "F01", "Van 1", 2023, "DIESEL", 1500, "DISPONIVEL");
        var v2 = new VeiculoOpcao(2, "BBB2B22", "F02", "Furgão 2", 2022, "FLEX", 3600, "DISPONIVEL");

        var comb = List.of(
                new GastoCombustivel(1, LocalDate.of(2026, 11, 10), 1000, new BigDecimal("40.000"), new BigDecimal("240.00")),
                new GastoCombustivel(1, LocalDate.of(2026, 12, 15), 1400, new BigDecimal("50.000"), new BigDecimal("310.00")),
                new GastoCombustivel(2, LocalDate.of(2026, 12, 5), 3000, new BigDecimal("30.000"), new BigDecimal("180.00")),
                new GastoCombustivel(2, LocalDate.of(2026, 12, 20), 3600, new BigDecimal("35.000"), new BigDecimal("220.00"))
        );
        var man = List.of(
                new GastoManutencao(1, LocalDate.of(2026, 12, 18), 1450, new BigDecimal("300.00"), new BigDecimal("150.00"), BigDecimal.ZERO)
        );
        var viagens = List.of(
                new TrechoViagem(1, LocalDate.of(2026, 11, 12), 1000, 1200),
                new TrechoViagem(1, LocalDate.of(2026, 12, 20), 1200, 1500)
        );
        var fipes = List.of(
                new AvaliacaoFipe(10, 1, "AAA1A11", "F01", "001004-9", "outubro de 2026",
                        LocalDate.of(2026, 10, 15), new BigDecimal("90000.00"), OrigemFipe.MANUAL, null, null, null, 1),
                new AvaliacaoFipe(11, 1, "AAA1A11", "F01", "001004-9", "dezembro de 2026",
                        LocalDate.of(2026, 12, 15), new BigDecimal("86500.00"), OrigemFipe.BRASILAPI, null, null, null, 1)
        );

        var painel = CustoVeiculoService.consolidar(List.of(v1, v2), comb, man, viagens, fipes,
                LocalDate.of(2026, 11, 1), LocalDate.of(2026, 12, 31));

        assertEquals(2, painel.registros().size());
        var primeiro = painel.registros().get(0);
        assertEquals(1, primeiro.posicao());
        assertEquals(1, primeiro.veiculoId());
        assertEquals(new BigDecimal("550.00"), primeiro.combustivel());
        assertEquals(new BigDecimal("450.00"), primeiro.manutencao());
        assertEquals(new BigDecimal("1000.00"), primeiro.operacional());
        // Viagens somam 500 km (1000->1200 e 1200->1500) e leituras vão de 1000 a 1500 (500 km): não dobra.
        assertEquals(500L, primeiro.kmRodados());
        assertEquals(new BigDecimal("2.00"), primeiro.custoPorKm());
        // Desvalorização FIPE de 3.500,00 permanece separada do custo operacional (1.000,00).
        assertEquals(new BigDecimal("3500.00"), primeiro.desvalorizacaoFipe());

        var segundo = painel.registros().get(1);
        assertEquals(2, segundo.posicao());
        assertEquals(new BigDecimal("400.00"), segundo.operacional());
        // Sem saídas registradas, usa a diferença de hodômetro dos dois abastecimentos (3600 - 3000 = 600 km).
        assertEquals(600L, segundo.kmRodados());

        assertEquals(2, painel.evolucao().size());
        assertEquals("2026-11", painel.evolucao().get(0).mes());
        assertEquals(new BigDecimal("240.00"), painel.evolucao().get(0).operacional());
        assertEquals("2026-12", painel.evolucao().get(1).mes());
        assertEquals(new BigDecimal("1160.00"), painel.evolucao().get(1).operacional());

        assertEquals(new BigDecimal("1400.00"), painel.resumo().operacional());
        assertEquals(1100L, painel.resumo().kmRodados());
        assertEquals(new BigDecimal("86500.00"), painel.resumo().fipeAtualTotal());
        assertEquals(new BigDecimal("3500.00"), painel.resumo().desvalorizacaoFipe());
    }
}
