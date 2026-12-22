package com.storebase.service;

import com.storebase.model.ItemCalculo;
import com.storebase.model.RegraTributaria;
import com.storebase.model.ResultadoImposto;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** CT57. As aliquotas sao ficticias, e os valores esperados foram feitos a mao (D20). */
class CalculadoraTributariaServiceTest {

    private final CalculadoraTributariaService calculadora = new CalculadoraTributariaService();

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', textBlock = """
            # cenario               | cst | qtd | valor   | temIs | cbs  | uf  | mun | red  | is | isUn | icms | ipi | base    | vCbs  | vUf  | vMun | vIs   | vIcms | vIpi | total
            integral                | 000 | 1   | 1000.00 | false | 8.8  | 6.5 | 2.7 | 0    | 0  | 0    | 0    | 0   | 1000.00 | 88.00 | 65.00| 27.00| 0.00  | 0.00  | 0.00 | 180.00
            reducao de 60%          | 200 | 1   | 1000.00 | false | 8.8  | 6.5 | 2.7 | 60   | 0  | 0    | 0    | 0   | 1000.00 | 35.20 | 26.00| 10.80| 0.00  | 0.00  | 0.00 | 72.00
            sem incidencia          | 410 | 1   | 1000.00 | false | 0    | 0   | 0   | 0    | 0  | 0    | 0    | 0   | 1000.00 | 0.00  | 0.00 | 0.00 | 0.00  | 0.00  | 0.00 | 0.00
            IS entra na base        | 000 | 3   | 200.00  | true  | 10   | 5   | 5   | 0    | 20 | 1.50 | 0    | 0   | 244.50  | 24.45 | 12.23| 12.23| 44.50 | 0.00  | 0.00 | 93.41
            regra com IS sem marca  | 000 | 3   | 200.00  | false | 10   | 5   | 5   | 0    | 20 | 1.50 | 0    | 0   | 200.00  | 20.00 | 10.00| 10.00| 0.00  | 0.00  | 0.00 | 40.00
            ICMS e IPI fora da base | 000 | 1   | 500.00  | false | 10   | 1   | 1   | 0    | 0  | 0    | 18   | 5   | 500.00  | 50.00 | 5.00 | 5.00 | 0.00  | 90.00 | 25.00| 175.00
            meio centavo sobe       | 000 | 1   | 0.50    | false | 1    | 0.9 | 0   | 0    | 0  | 0    | 0    | 0   | 0.50    | 0.01  | 0.00 | 0.00 | 0.00  | 0.00  | 0.00 | 0.01
            """)
    void calculaOsTributosDoItem(String cenario, String cst, int quantidade, BigDecimal valor, boolean incideIs,
                                 BigDecimal cbs, BigDecimal uf, BigDecimal mun, BigDecimal reducao,
                                 BigDecimal is, BigDecimal isUnitario, BigDecimal icms, BigDecimal ipi,
                                 BigDecimal base, BigDecimal valorCbs, BigDecimal valorUf, BigDecimal valorMun,
                                 BigDecimal valorIs, BigDecimal valorIcms, BigDecimal valorIpi, BigDecimal total) {
        RegraTributaria regra = new RegraTributaria(1L, "12345678", "PR", null, LocalDate.of(2030, 1, 1), null,
                cst, cst + "999", cbs, uf, mun, reducao, is, isUnitario, null, icms, null, ipi);

        ResultadoImposto resultado = calculadora.calcular(new ItemCalculo(quantidade, valor, incideIs), regra);

        assertEquals(List.of(base, valorCbs, valorUf, valorMun, valorIs, valorIcms, valorIpi, total),
                List.of(resultado.baseCalculo(), resultado.valorCbs(), resultado.valorIbsUf(),
                        resultado.valorIbsMun(), resultado.valorIs(), resultado.valorIcms(),
                        resultado.valorIpi(), resultado.totalTributos()));
    }

    @Test
    void aliquotaComReducaoFicaComQuatroCasas() {
        BigDecimal zero = BigDecimal.ZERO;
        RegraTributaria regra = new RegraTributaria(1L, "12345678", "PR", null, LocalDate.of(2030, 1, 1), null,
                "200", "200999", new BigDecimal("1.2345"), zero, zero, new BigDecimal("33.3333"),
                zero, zero, null, zero, null, zero);
        // 1,2345 x 0,666667 = 0,82300041
        assertEquals(new BigDecimal("0.8230"),
                calculadora.calcular(new ItemCalculo(1, BigDecimal.TEN, false), regra).aliqCbs());
    }

    @ParameterizedTest(name = "{0} com desconto de {1}")
    @CsvSource({
            "10.00 10.00 10.00, 10.00, 6.67 6.67 6.66",
            "100.00 50.00, 15.00, 90.00 45.00",
            "10.00 5.00, 0, 10.00 5.00",
            "10.00 5.00, 15.00, 0.00 0.00",
            "0.00 0.00, 0, 0.00 0.00",
            // Sobra de 2 centavos num ultimo item de 1: o resto volta para o anterior.
            "1.00 1.00 1.00 0.01, 2.00, 0.34 0.34 0.33 0.00"})
    void descontoRateadoFechaComOTotal(String valores, BigDecimal desconto, String esperados) {
        List<BigDecimal> brutos = lista(valores);
        List<BigDecimal> liquidos = calculadora.ratearDesconto(brutos, desconto);

        assertEquals(lista(esperados), liquidos);
        assertEquals(0, soma(brutos).subtract(desconto).compareTo(soma(liquidos)));
    }

    private static List<BigDecimal> lista(String valores) {
        return Arrays.stream(valores.split(" ")).map(BigDecimal::new).toList();
    }

    private static BigDecimal soma(List<BigDecimal> valores) {
        return valores.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
