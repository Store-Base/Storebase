package com.storebase.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

/** Contas e textos usados pelas telas de impostos, sem banco. */
final class ContaFiscal {

    private static final BigDecimal CEM = BigDecimal.valueOf(100);

    private ContaFiscal() {
    }

    static BigDecimal dinheiro(BigDecimal valor) {
        return valor.setScale(2, RoundingMode.HALF_UP);
    }

    static BigDecimal percentual(BigDecimal base, BigDecimal aliquota) {
        return dinheiro(base.multiply(aliquota).movePointLeft(2));
    }

    static String reais(BigDecimal valor) {
        return "R$ " + formato("#,##0.00").format(valor);
    }

    static String taxa(BigDecimal aliquota) {
        return formato("0.##").format(aliquota) + "%";
    }

    private static DecimalFormat formato(String desenho) {
        DecimalFormat formato = new DecimalFormat(desenho, DecimalFormatSymbols.getInstance(Locale.forLanguageTag("pt-BR")));
        formato.setRoundingMode(RoundingMode.HALF_UP);
        return formato;
    }

    /**
     * MVA ajustada de uma operacao interestadual, em percentual: {[(1 + MVA) x (1 - inter) / (1 - intra)] - 1}.
     * Formula do RICMS de Minas Gerais (2023), anexo VII; cada estado diz quando ela se aplica.
     */
    static BigDecimal mvaAjustada(BigDecimal mvaOriginal, BigDecimal inter, BigDecimal intra) {
        BigDecimal um = BigDecimal.ONE;
        return um.add(mvaOriginal.movePointLeft(2))
                .multiply(um.subtract(inter.movePointLeft(2)))
                .divide(um.subtract(intra.movePointLeft(2)), 10, RoundingMode.HALF_UP)
                .subtract(um).multiply(CEM).setScale(4, RoundingMode.HALF_UP);
    }

    /**
     * DIFAL de uma compra para uso, consumo ou ativo. Na base dupla (LC 87/1996, art. 13, par. 6, com a redacao da
     * LC 190/2022), o ICMS da origem sai do valor e o do destino entra "por dentro". Na base unica, vale a
     * diferenca das aliquotas sobre o valor da operacao.
     *
     * @return base da origem, ICMS da origem, base do destino, DIFAL e FCP
     */
    static BigDecimal[] difalDeCompra(BigDecimal valor, BigDecimal inter, BigDecimal interna, BigDecimal fcp,
                                      boolean baseDupla) {
        BigDecimal icmsOrigem = percentual(valor, inter);
        BigDecimal baseDestino = baseDupla
                ? valor.subtract(icmsOrigem).divide(BigDecimal.ONE.subtract(interna.movePointLeft(2)), 2,
                        RoundingMode.HALF_UP)
                : valor;
        BigDecimal difal = percentual(baseDestino, interna).subtract(icmsOrigem).max(dinheiro(BigDecimal.ZERO));
        return new BigDecimal[]{valor, icmsOrigem, baseDestino, difal, percentual(baseDestino, fcp)};
    }
}
