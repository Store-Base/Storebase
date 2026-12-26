package com.storebase.service;

import com.storebase.model.Simulador.AnoProduto;
import com.storebase.model.Simulador.Parametro;
import com.storebase.model.Simulador.ProdutoFiscal;
import com.storebase.util.Dinheiro;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Preco e lucro de um produto de revenda, ano a ano. Supoe que o fornecedor (no regime nao cumulativo) continua
 * recebendo o mesmo, ja sem impostos, e so troca os impostos da nota.
 */
final class CalculoReforma {

    static final int PRIMEIRO_ANO = 2026;
    static final int ULTIMO_ANO = 2033;

    private final Map<String, Double> parametros;

    CalculoReforma(List<Parametro> valores) {
        this.parametros = valores.stream()
                .collect(Collectors.toMap(p -> p.codigo() + "/" + p.ano(), p -> p.valor().doubleValue()));
    }

    static List<Integer> anos() {
        List<Integer> anos = new ArrayList<>();
        for (int ano = PRIMEIRO_ANO; ano <= ULTIMO_ANO; ano++) {
            anos.add(ano);
        }
        return anos;
    }

    private double p(String codigo, int ano) {
        Double valor = parametros.get(codigo + "/" + ano);
        if (valor == null) {
            throw new IllegalStateException("Falta o parâmetro fiscal " + codigo + " de " + ano + ".");
        }
        return valor;
    }

    /**
     * @param regime       SIMPLES, LUCRO_PRESUMIDO ou LUCRO_REAL
     * @param manterMargem o lucro por unidade fica igual ao de hoje; senao, o preco fica
     */
    List<AnoProduto> simular(ProdutoFiscal produto, String regime, boolean manterMargem) {
        double preco = produto.preco().doubleValue();
        double custo = produto.custo().doubleValue();
        double icms = produto.icms().doubleValue() / 100;
        double reducao = produto.reducao().doubleValue() / 100;
        if ("SIMPLES".equals(regime)) {
            // Tudo dentro do DAS, com o mesmo total: nem preco nem lucro mudam por aqui.
            return anos().stream().map(ano -> ano(ano, preco, 0, 0, 0, preco - custo, preco)).toList();
        }
        boolean real = "LUCRO_REAL".equals(regime);
        double naoCumulativo = (p("PIS_NAO_CUMULATIVO", 0) + p("COFINS_NAO_CUMULATIVO", 0)) / 100;
        double taxa = real ? naoCumulativo : (p("PIS_CUMULATIVO", 0) + p("COFINS_CUMULATIVO", 0)) / 100;
        double liquidoFornecedor = custo * (1 - icms) * (1 - naoCumulativo);
        double custoHoje = real ? liquidoFornecedor : custo * (1 - icms);
        double lucroHoje = preco * (1 - icms) * (1 - taxa) - custoHoje;

        List<AnoProduto> linhas = new ArrayList<>();
        linhas.add(ano(PRIMEIRO_ANO, preco, preco * icms, 0, 0, lucroHoje, preco));
        for (int ano = PRIMEIRO_ANO + 1; ano <= ULTIMO_ANO; ano++) {
            double local = icms * p("ICMS_RESTANTE", ano) / 100;
            double aliquota = (p("CBS", ano) + p("IBS", ano)) / 100 * (1 - reducao);
            double fator = 1 + aliquota * (1 - local);
            double semIbsCbs = manterMargem ? (lucroHoje + liquidoFornecedor) / (1 - local) : preco / fator;
            linhas.add(ano(ano, semIbsCbs * fator, semIbsCbs * local, semIbsCbs * aliquota * (1 - local),
                    liquidoFornecedor * aliquota, semIbsCbs * (1 - local) - liquidoFornecedor, preco));
        }
        return linhas;
    }

    private static AnoProduto ano(int ano, double preco, double icms, double ibsCbs, double credito, double lucro,
                                  double precoHoje) {
        return new AnoProduto(ano, dinheiro(preco), dinheiro(icms), dinheiro(ibsCbs), dinheiro(credito),
                dinheiro(lucro), variacao(preco, precoHoje));
    }

    static BigDecimal variacao(double novo, double antigo) {
        return antigo == 0 ? Dinheiro.ZERO
                : BigDecimal.valueOf((novo / antigo - 1) * 100).setScale(2, RoundingMode.HALF_UP);
    }

    static BigDecimal dinheiro(double valor) {
        return BigDecimal.valueOf(valor).setScale(2, RoundingMode.HALF_UP);
    }
}
