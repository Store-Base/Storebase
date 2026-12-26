package com.storebase.service;

import com.storebase.model.Simulador.AnoProduto;
import com.storebase.model.Simulador.Atividade;
import com.storebase.model.Simulador.EntradaRegime;
import com.storebase.model.Simulador.FaixaSimples;
import com.storebase.model.Simulador.Parametro;
import com.storebase.model.Simulador.ProdutoFiscal;
import com.storebase.model.Simulador.Regime;
import com.storebase.model.Simulador.ResultadoRegime;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** As contas dos simuladores, conferidas a mao. */
class CalculoFiscalTest {

    private static Parametro p(String codigo, int ano, String valor) {
        return new Parametro(codigo, ano, new BigDecimal(valor), codigo, "teste", null, null, false);
    }

    private static List<Parametro> parametros() {
        List<Parametro> lista = new ArrayList<>(List.of(
                p("PIS_CUMULATIVO", 0, "0.65"), p("COFINS_CUMULATIVO", 0, "3"),
                p("PIS_NAO_CUMULATIVO", 0, "1.65"), p("COFINS_NAO_CUMULATIVO", 0, "7.6"),
                p("IRPJ", 0, "15"), p("IRPJ_ADICIONAL", 0, "10"), p("IRPJ_ADICIONAL_ACIMA_DE", 0, "240000"),
                p("CSLL", 0, "9"), p("PRESUNCAO_IRPJ_COMERCIO", 0, "8"), p("PRESUNCAO_CSLL_COMERCIO", 0, "12"),
                p("PRESUNCAO_IRPJ_SERVICO", 0, "32"), p("PRESUNCAO_CSLL_SERVICO", 0, "32"),
                p("ACRESCIMO_ACIMA_DE", 0, "5000000"), p("INSS_PATRONAL", 0, "20"), p("FGTS", 0, "8"),
                p("FATOR_R", 0, "28"), p("LIMITE_SIMPLES", 0, "4800000"), p("SUBLIMITE_SIMPLES", 0, "3600000"),
                p("LIMITE_PRESUMIDO", 0, "78000000"),
                p("MEI_LIMITE", 2026, "81000"), p("SALARIO_MINIMO", 2026, "1621"), p("MEI_ICMS", 2026, "1"),
                p("MEI_ISS", 2026, "5"), p("MEI_CBS_IBS", 2026, "0"), p("MESES_PIS_COFINS", 2026, "12"),
                p("ACRESCIMO_IRPJ", 2026, "10"), p("ACRESCIMO_CSLL", 2026, "7.5")));
        for (int ano = 2026; ano <= 2033; ano++) {
            lista.add(p("CBS", ano, ano == 2026 ? "0" : ano <= 2028 ? "10.4" : "10.5"));
            lista.add(p("IBS", ano, ano == 2026 ? "0" : ano <= 2028 ? "0.1" : ano == 2033 ? "18.7" : "5"));
            lista.add(p("ICMS_RESTANTE", ano, ano >= 2033 ? "0" : "100"));
        }
        return lista;
    }

    private static List<FaixaSimples> faixas() {
        String[][] anexo1 = {{"180000", "4", "0"}, {"360000", "7.3", "5940"}, {"720000", "9.5", "13860"},
                {"1800000", "10.7", "22500"}, {"3600000", "14.3", "87300"}, {"4800000", "19", "378000"}};
        List<FaixaSimples> lista = new ArrayList<>();
        for (int i = 0; i < anexo1.length; i++) {
            lista.add(new FaixaSimples(1, 2026, i + 1, new BigDecimal(anexo1[i][0]), new BigDecimal(anexo1[i][1]),
                    new BigDecimal(anexo1[i][2]), "teste", null, null));
        }
        return lista;
    }

    private static ResultadoRegime simular(String receita) {
        BigDecimal cem = new BigDecimal("100");
        return new CalculoRegime(parametros(), faixas(), 2026).simular(new EntradaRegime(2026, Atividade.COMERCIO,
                new BigDecimal(receita), new BigDecimal("300000"), new BigDecimal("50000"), new BigDecimal("60000"),
                new BigDecimal("36000"), new BigDecimal("2"), new BigDecimal("5.8"), new BigDecimal("18"),
                new BigDecimal("5"), cem, List.of(cem)));
    }

    @Test
    void comparaOsRegimesComAContaAberta() {
        ResultadoRegime resultado = simular("600000");
        List<Regime> regimes = resultado.regimes();
        assertFalse(regimes.get(0).permitido()); // passa do limite do MEI
        // Anexo I, faixa 3: 600.000 x 9,5% - 13.860 = 43.140, mais 4.800 de FGTS.
        assertEquals(new BigDecimal("47940.00"), regimes.get(1).total());
        // ICMS 54.000 + PIS/Cofins 17.958 + IRPJ 7.200 + CSLL 6.480 + INSS 23.880 + FGTS 4.800.
        assertEquals(new BigDecimal("114318.00"), regimes.get(2).total());
        // ICMS 54.000 + PIS/Cofins 22.755 + IRPJ 7.284,75 + CSLL 4.370,85 + INSS 23.880 + FGTS 4.800.
        assertEquals(new BigDecimal("117090.60"), regimes.get(3).total());
        assertEquals("SIMPLES", resultado.menor());
        assertEquals(new BigDecimal("1200000.00"), resultado.cenarios().get(0).receita());
        assertTrue(regimes.stream().allMatch(regime -> regime.linhas().stream()
                .map(linha -> linha.valor()).reduce(BigDecimal.ZERO, BigDecimal::add)
                .compareTo(regime.total()) == 0));
    }

    @Test
    void reformaMantemOPrecoOuALucro() {
        ProdutoFiscal produto = new ProdutoFiscal(1, "A", "Produto", "Geral", null, 0, new BigDecimal("100"),
                new BigDecimal("60"), BigDecimal.TEN, new BigDecimal("18"), BigDecimal.ZERO);
        CalculoReforma calculo = new CalculoReforma(parametros());

        List<AnoProduto> preco = calculo.simular(produto, "LUCRO_PRESUMIDO", false);
        // Hoje: 100 x 82% x 96,35% - 60 x 82% = 29,81.
        assertEquals(new BigDecimal("29.81"), preco.get(0).lucro());
        assertEquals(new BigDecimal("100.00"), preco.get(1).preco());
        assertEquals(new BigDecimal("30.85"), preco.get(1).lucro());

        List<AnoProduto> margem = calculo.simular(produto, "LUCRO_PRESUMIDO", true);
        assertEquals(new BigDecimal("29.81"), margem.get(1).lucro());
        assertEquals(new BigDecimal("98.62"), margem.get(1).preco());
        assertEquals(new BigDecimal("96.20"), margem.get(7).preco());

        assertEquals(new BigDecimal("100.00"), calculo.simular(produto, "SIMPLES", true).get(7).preco());
    }
}
