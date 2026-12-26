package com.storebase.service;

import com.storebase.model.ItemCalculo;
import com.storebase.model.OperacaoFiscal;
import com.storebase.model.RegraTributaria;
import com.storebase.model.ResultadoImposto;
import com.storebase.model.Tributo;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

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
        BigDecimal zero = BigDecimal.ZERO;
        RegraTributaria regra = new RegraTributaria(1L, "12345678", "PR", null, LocalDate.of(2030, 1, 1), null,
                cst, cst + "999", cbs, uf, mun, reducao, is, isUnitario, null, icms, null, ipi, zero, zero, zero);

        ResultadoImposto resultado = calculadora.calcular(new ItemCalculo(BigDecimal.valueOf(quantidade), valor, incideIs), regra,
                OperacaoFiscal.SEM_DADOS);

        assertEquals(List.of(base, valorCbs, valorUf, valorMun, valorIs, valorIcms, valorIpi, total),
                List.of(resultado.baseCalculo(), resultado.valorCbs(), resultado.valorIbsUf(),
                        resultado.valorIbsMun(), resultado.valorIs(), resultado.valorIcms(),
                        resultado.valorIpi(), resultado.totalTributos()));
    }

    /** Valor de 1.000, ICMS de 18%, ICMS-ST de 18%, MVA de 40%, reducao de 50% e IPI de 10%. */
    @ParameterizedTest(name = "CFOP {0}, CST {1}, somam {3}")
    @CsvSource(delimiter = '|', textBlock = """
            # cfop | cst | ipi | somam          | icms   | st     | somado
            5102   | 00  | 50  | IPI            | 180.00 | 0.00   | 100.00
            5102   | 00  | 53  | IPI            | 180.00 | 0.00   | 0.00
            5102   | 00  | 50  |                | 180.00 | 0.00   | 0.00
            5102   | 20  | 53  | IPI            | 90.00  | 0.00   | 0.00
            5102   | 40  | 53  | IPI            | 0.00   | 0.00   | 0.00
            5405   | 60  | 53  | ICMS_ST        | 0.00   | 0.00   | 0.00
            5403   | 10  | 53  | ICMS_ST        | 180.00 | 72.00  | 72.00
            5403   | 10  | 50  | IPI,ICMS_ST    | 180.00 | 97.20  | 197.20
            5403   | 70  | 53  | ICMS_ST        | 90.00  | 36.00  | 36.00
            5403   | 30  | 53  | ICMS_ST        | 0.00   | 252.00 | 252.00
            5403   | 202 | 50  | ICMS_ST        | 0.00   | 72.00  | 72.00
            5102   | 00  | 53  | CBS,IBS        | 180.00 | 0.00   | 110.00
            5102   | 00  | 53  | IBS            | 180.00 | 0.00   | 10.00
            """)
    void somaSoOQueECobradoPorFora(String cfop, String cst, String cstIpi, String somam, BigDecimal icms,
                                   BigDecimal st, BigDecimal somado) {
        BigDecimal zero = BigDecimal.ZERO;
        RegraTributaria regra = new RegraTributaria(1L, "12345678", "PR", null, LocalDate.of(2030, 1, 1), null,
                "000", "000999", BigDecimal.TEN, new BigDecimal("0.6"), new BigDecimal("0.4"), zero, zero, zero,
                null, new BigDecimal("18"), cstIpi, BigDecimal.TEN, new BigDecimal("50"), new BigDecimal("40"),
                new BigDecimal("18"));
        Set<Tributo> permitidos = somam == null ? Set.of()
                : Arrays.stream(somam.split(",")).map(Tributo::valueOf).collect(Collectors.toSet());

        ResultadoImposto resultado = calculadora.calcular(new ItemCalculo(BigDecimal.valueOf(1), new BigDecimal("1000.00"), false), regra,
                new OperacaoFiscal(cfop, cst, permitidos));

        assertEquals(List.of(icms, st, somado),
                List.of(resultado.valorIcms(), resultado.valorIcmsSt(), resultado.valorSomado()));
    }

    @Test
    void aliquotaComReducaoFicaComQuatroCasas() {
        BigDecimal zero = BigDecimal.ZERO;
        RegraTributaria regra = new RegraTributaria(1L, "12345678", "PR", null, LocalDate.of(2030, 1, 1), null,
                "200", "200999", new BigDecimal("1.2345"), zero, zero, new BigDecimal("33.3333"),
                zero, zero, null, zero, null, zero, zero, zero, zero);
        // 1,2345 x 0,666667 = 0,82300041
        assertEquals(new BigDecimal("0.8230"),
                calculadora.calcular(new ItemCalculo(BigDecimal.valueOf(1), BigDecimal.TEN, false), regra, OperacaoFiscal.SEM_DADOS).aliqCbs());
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
