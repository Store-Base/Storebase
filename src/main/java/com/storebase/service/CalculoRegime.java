package com.storebase.service;

import com.storebase.model.Simulador.Atividade;
import com.storebase.model.Simulador.Cenario;
import com.storebase.model.Simulador.EntradaRegime;
import com.storebase.model.Simulador.FaixaSimples;
import com.storebase.model.Simulador.Linha;
import com.storebase.model.Simulador.Parametro;
import com.storebase.model.Simulador.Regime;
import com.storebase.model.Simulador.ResultadoRegime;
import com.storebase.util.Dinheiro;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Quanto a empresa pagaria em um ano em cada regime. Sem banco: as aliquotas chegam de fora. O preco cobrado do
 * cliente e mantido, entao a CBS e o IBS (por fora) saem de dentro da receita informada.
 */
final class CalculoRegime {

    private static final double MESES = 12;

    private final Map<String, Double> parametros;
    private final List<FaixaSimples> faixas;

    CalculoRegime(List<Parametro> valores, List<FaixaSimples> faixas, int ano) {
        this.parametros = valores.stream().filter(p -> p.ano() == 0 || p.ano() == ano)
                .collect(Collectors.toMap(Parametro::codigo, p -> p.valor().doubleValue()));
        this.faixas = faixas.stream().filter(f -> f.ano() == ano)
                .sorted(Comparator.comparingInt(FaixaSimples::faixa)).toList();
    }

    ResultadoRegime simular(EntradaRegime entrada) {
        Valores v = Valores.de(entrada);
        List<Regime> regimes = regimes(v);
        String menor = regimes.stream().filter(Regime::permitido).min(Comparator.comparing(Regime::total))
                .map(Regime::codigo).orElse(null);
        List<Cenario> cenarios = entrada.crescimentos().stream().map(crescimento -> {
            Valores maior = v.crescendo(crescimento.doubleValue() / 100);
            return new Cenario(crescimento, dinheiro(maior.receita), regimes(maior).stream()
                    .map(regime -> regime.permitido() ? regime.total() : null).toList());
        }).toList();
        return new ResultadoRegime(regimes, menor, cenarios);
    }

    private List<Regime> regimes(Valores v) {
        return List.of(mei(v), simples(v), lucro(v, false), lucro(v, true));
    }

    private double p(String codigo) {
        Double valor = parametros.get(codigo);
        if (valor == null) {
            throw new IllegalStateException("Falta o parâmetro fiscal " + codigo + ".");
        }
        return valor;
    }

    private double pct(String codigo) {
        return p(codigo) / 100;
    }

    private Regime mei(Valores v) {
        double limite = p("MEI_LIMITE");
        String motivo = v.atividade == Atividade.SERVICOS_ANEXO_IV || v.atividade == Atividade.SERVICOS_FATOR_R
                ? "A atividade escolhida, em regra, não pode ser MEI."
                : v.receita > limite ? "A receita passa do limite de " + reais(limite) + "." : null;
        boolean servico = v.servico();
        double fixo = 0.05 * p("SALARIO_MINIMO") + p(servico ? "MEI_ISS" : "MEI_ICMS") + p("MEI_CBS_IBS");
        List<Linha> linhas = new ArrayList<>();
        linhas.add(linha("DAS fixo do MEI", MESES * fixo, "12 x (5% de " + reais(p("SALARIO_MINIMO")) + " + "
                + reais(p(servico ? "MEI_ISS" : "MEI_ICMS")) + (servico ? " de ISS" : " de ICMS") + " + "
                + reais(p("MEI_CBS_IBS")) + " de CBS e IBS)"));
        somar(linhas, "INSS patronal do empregado", 0.03 * v.salarios, "3% de " + reais(v.salarios));
        somar(linhas, "FGTS", pct("FGTS") * v.salarios, porcento(p("FGTS")) + " de " + reais(v.salarios));
        List<String> avisos = new ArrayList<>();
        avisos.add("O MEI tem limite de empregados e uma lista própria de atividades: confira no Portal do "
                + "Empreendedor.");
        if (v.proLabore > 0) {
            avisos.add("No MEI não há pró-labore com INSS patronal: o valor informado não gerou imposto aqui.");
        }
        return montar("MEI", "MEI", motivo, v, linhas, avisos);
    }

    private Regime simples(Valores v) {
        List<String> avisos = new ArrayList<>();
        String motivo = v.receita > p("LIMITE_SIMPLES")
                ? "A receita passa do limite de " + reais(p("LIMITE_SIMPLES")) + "." : null;
        int anexo = switch (v.atividade) {
            case COMERCIO -> 1;
            case INDUSTRIA -> 2;
            case SERVICOS -> 3;
            case SERVICOS_ANEXO_IV -> 4;
            case SERVICOS_FATOR_R -> {
                double folha = v.salarios * (1 + pct("FGTS")) + v.proLabore;
                double razao = v.receita == 0 ? 0 : folha / v.receita;
                avisos.add("Fator R: folha de " + reais(folha) + " sobre a receita dá " + porcento(razao * 100)
                        + "; a partir de " + porcento(p("FATOR_R")) + " vale o Anexo III.");
                yield razao >= pct("FATOR_R") ? 3 : 5;
            }
        };
        FaixaSimples faixa = faixas.stream().filter(f -> f.anexo() == anexo && v.receita <= f.ate().doubleValue())
                .findFirst().orElseGet(() -> faixas.stream().filter(f -> f.anexo() == anexo && f.faixa() == 6)
                        .findFirst().orElseThrow(() -> new IllegalStateException("Falta a tabela do Simples.")));
        double nominal = faixa.aliquota().doubleValue() / 100;
        double deduzir = faixa.deduzir().doubleValue();
        double efetiva = v.receita == 0 ? 0 : Math.max(0, v.receita * nominal - deduzir) / v.receita;
        List<Linha> linhas = new ArrayList<>();
        linhas.add(linha("DAS (Anexo " + List.of("I", "II", "III", "IV", "V").get(anexo - 1) + ", faixa "
                + faixa.faixa() + ")", efetiva * v.receita, "alíquota efetiva (" + reais(v.receita) + " x "
                + porcento(nominal * 100) + " - " + reais(deduzir) + ") / " + reais(v.receita) + " = "
                + porcento(efetiva * 100) + ", sobre a receita"));
        if (v.receita > p("SUBLIMITE_SIMPLES")) {
            double local = local(v, v.receita);
            somar(linhas, v.servico() ? "ISS fora do DAS" : "ICMS fora do DAS", local, "acima do sublimite de "
                    + reais(p("SUBLIMITE_SIMPLES")) + ", pela alíquota informada");
        }
        if (anexo == 4) {
            double patronal = v.salarios * (pct("INSS_PATRONAL") + v.rat) + v.proLabore * pct("INSS_PATRONAL");
            somar(linhas, "INSS patronal (fora do DAS no Anexo IV)", patronal, porcento(p("INSS_PATRONAL"))
                    + " de salários e pró-labore, mais RAT de " + porcento(v.rat * 100) + " sobre salários");
        }
        somar(linhas, "FGTS", pct("FGTS") * v.salarios, porcento(p("FGTS")) + " de " + reais(v.salarios));
        avisos.add("No Simples, a CBS e o IBS ficam dentro do DAS. A opção de recolher os dois por fora não entra "
                + "nesta conta.");
        return montar("SIMPLES", "Simples Nacional", motivo, v, linhas, avisos);
    }

    /** ICMS do comercio e da industria, ja com o credito da compra; ISS dos servicos. */
    private double local(Valores v, double receitaSemIbsCbs) {
        return v.servico() ? v.iss * receitaSemIbsCbs
                : Math.max(0, v.icms * receitaSemIbsCbs - v.icms * v.custo * v.comCredito);
    }

    private Regime lucro(Valores v, boolean real) {
        double parteAntiga = p("MESES_PIS_COFINS") / MESES;
        double aliquota = pct("CBS") + pct("IBS");
        double dentro = v.servico() ? v.iss : v.icms;
        double antiga = v.receita * parteAntiga;
        double nova = v.receita - antiga;
        // O preco ao cliente nao muda: V + aliquota x (V - imposto local) = receita.
        double novaSemIbsCbs = nova / (1 + aliquota * (1 - dentro));
        double bruta = antiga + novaSemIbsCbs;
        double custoComCredito = v.custo * v.comCredito;
        double icms = local(v, bruta);

        double pisCofins;
        String contaPisCofins;
        double taxa = real ? pct("PIS_NAO_CUMULATIVO") + pct("COFINS_NAO_CUMULATIVO")
                : pct("PIS_CUMULATIVO") + pct("COFINS_CUMULATIVO");
        double semIcms = v.servico() ? 0 : v.icms;
        pisCofins = taxa * antiga * (1 - semIcms);
        contaPisCofins = porcento(taxa * 100) + " de " + reais(antiga) + (v.servico() ? "" : " sem o ICMS");
        if (real) {
            double credito = taxa * custoComCredito * parteAntiga * (1 - semIcms);
            pisCofins = Math.max(0, pisCofins - credito);
            contaPisCofins += " - crédito de " + reais(credito) + " das compras";
        }
        double debito = aliquota * novaSemIbsCbs * (1 - dentro);
        double creditoNovo = aliquota * custoComCredito * (1 - parteAntiga) / (1 + aliquota);
        double ibsCbs = Math.max(0, debito - creditoNovo);

        double folha = v.salarios + v.proLabore;
        double patronal = v.salarios * (pct("INSS_PATRONAL") + v.rat + v.terceiros)
                + v.proLabore * pct("INSS_PATRONAL");
        double fgts = v.salarios * pct("FGTS");

        List<Linha> linhas = new ArrayList<>();
        somar(linhas, v.servico() ? "ISS" : "ICMS", icms, porcento(dentro * 100) + " de " + reais(bruta)
                + (v.servico() ? "" : " - o crédito das compras"));
        somar(linhas, "PIS e Cofins", pisCofins, contaPisCofins);
        somar(linhas, "CBS e IBS", ibsCbs, porcento(aliquota * 100) + " por fora sobre " + reais(novaSemIbsCbs)
                + (v.servico() ? " sem o ISS" : " sem o ICMS") + " - crédito de " + reais(creditoNovo)
                + " das compras");
        double baseIrpj;
        double baseCsll;
        String contaIrpj;
        String contaCsll;
        if (real) {
            double lucro = Math.max(0, v.receita - icms - pisCofins - ibsCbs - v.custo - v.despesas - folha
                    - patronal - fgts);
            baseIrpj = lucro;
            baseCsll = lucro;
            contaIrpj = contaCsll = "lucro de " + reais(lucro) + " (receita - impostos do pedido de venda - custo - despesas - "
                    + "folha e encargos)";
        } else {
            String tipo = v.servico() ? "SERVICO" : "COMERCIO";
            double excesso = Math.max(0, bruta - p("ACRESCIMO_ACIMA_DE"));
            double irpj = pct("PRESUNCAO_IRPJ_" + tipo);
            double csll = pct("PRESUNCAO_CSLL_" + tipo);
            baseIrpj = irpj * (bruta + excesso * pct("ACRESCIMO_IRPJ"));
            baseCsll = csll * (bruta + excesso * pct("ACRESCIMO_CSLL"));
            contaIrpj = "presunção de " + porcento(irpj * 100) + " sobre " + reais(bruta) + " = " + reais(baseIrpj);
            contaCsll = "presunção de " + porcento(csll * 100) + " sobre " + reais(bruta) + " = " + reais(baseCsll);
        }
        double adicional = pct("IRPJ_ADICIONAL") * Math.max(0, baseIrpj - p("IRPJ_ADICIONAL_ACIMA_DE"));
        somar(linhas, "IRPJ", pct("IRPJ") * baseIrpj + adicional, porcento(p("IRPJ")) + " da base + "
                + porcento(p("IRPJ_ADICIONAL")) + " do que passa de " + reais(p("IRPJ_ADICIONAL_ACIMA_DE"))
                + "; " + contaIrpj);
        somar(linhas, "CSLL", pct("CSLL") * baseCsll, porcento(p("CSLL")) + " da base; " + contaCsll);
        somar(linhas, "INSS patronal", patronal, porcento(p("INSS_PATRONAL")) + " de salários e pró-labore, mais "
                + porcento((v.rat + v.terceiros) * 100) + " de RAT e terceiros sobre salários");
        somar(linhas, "FGTS", fgts, porcento(p("FGTS")) + " de " + reais(v.salarios));

        String motivo = !real && v.receita > p("LIMITE_PRESUMIDO")
                ? "A receita passa do limite de " + reais(p("LIMITE_PRESUMIDO")) + "." : null;
        List<String> avisos = new ArrayList<>();
        if (real) {
            avisos.add("Sem adições, exclusões nem prejuízos de anos anteriores, que mudam o Lucro Real.");
        }
        return montar(real ? "LUCRO_REAL" : "LUCRO_PRESUMIDO", real ? "Lucro Real" : "Lucro Presumido", motivo, v,
                linhas, avisos);
    }

    private Regime montar(String codigo, String nome, String motivo, Valores v, List<Linha> linhas,
                          List<String> avisos) {
        BigDecimal total = linhas.stream().map(Linha::valor).reduce(Dinheiro.ZERO, BigDecimal::add);
        BigDecimal percentual = v.receita == 0 ? BigDecimal.ZERO
                : total.multiply(BigDecimal.valueOf(100)).divide(dinheiro(v.receita), 2, RoundingMode.HALF_UP);
        BigDecimal sobra = dinheiro(v.receita - v.custo - v.despesas - v.salarios - v.proLabore).subtract(total);
        return new Regime(codigo, nome, motivo == null, motivo, total, percentual, sobra, linhas, avisos);
    }

    private static void somar(List<Linha> linhas, String nome, double valor, String conta) {
        if (Math.round(valor * 100) != 0) {
            linhas.add(linha(nome, valor, conta));
        }
    }

    private static Linha linha(String nome, double valor, String conta) {
        return new Linha(nome, dinheiro(valor), conta);
    }

    private static BigDecimal dinheiro(double valor) {
        return BigDecimal.valueOf(valor).setScale(2, RoundingMode.HALF_UP);
    }

    private static String reais(double valor) {
        return "R$ " + formatar(valor, 2);
    }

    private static String porcento(double valor) {
        return formatar(valor, 0) + "%";
    }

    private static String formatar(double valor, int minimo) {
        NumberFormat formato = NumberFormat.getNumberInstance(new Locale("pt", "BR"));
        formato.setMinimumFractionDigits(minimo);
        formato.setMaximumFractionDigits(2);
        return formato.format(valor);
    }

    /** A entrada ja em numeros, com os percentuais como fracao. */
    private record Valores(Atividade atividade, double receita, double custo, double despesas, double salarios,
                           double proLabore, double rat, double terceiros, double icms, double iss,
                           double comCredito) {

        static Valores de(EntradaRegime e) {
            Function<BigDecimal, Double> n = BigDecimal::doubleValue;
            return new Valores(e.atividade(), n.apply(e.receita()), n.apply(e.custo()), n.apply(e.despesas()),
                    n.apply(e.salarios()), n.apply(e.proLabore()), n.apply(e.rat()) / 100,
                    n.apply(e.terceiros()) / 100, n.apply(e.icms()) / 100, n.apply(e.iss()) / 100,
                    n.apply(e.comCredito()) / 100);
        }

        boolean servico() {
            return atividade != Atividade.COMERCIO && atividade != Atividade.INDUSTRIA;
        }

        /** Receita e custo crescem; folha e despesas ficam. */
        Valores crescendo(double taxa) {
            return new Valores(atividade, receita * (1 + taxa), custo * (1 + taxa), despesas, salarios, proLabore,
                    rat, terceiros, icms, iss, comCredito);
        }
    }
}
