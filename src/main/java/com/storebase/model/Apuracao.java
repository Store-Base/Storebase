package com.storebase.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Apuracao dos impostos de um mes, da empresa. Simulada, sem valor fiscal. */
public final class Apuracao {

    private Apuracao() {}

    /** Os impostos da apuracao, na ordem em que aparecem. */
    public enum Imposto {
        ICMS("ICMS"), ICMS_ST("ICMS por substituição tributária"), DIFAL("DIFAL e FCP"), IPI("IPI"), ISS("ISS"),
        PIS("PIS"), COFINS("Cofins"), CBS("CBS"), IBS("IBS"), IS("Imposto Seletivo");

        private final String nome;

        Imposto(String nome) {
            this.nome = nome;
        }

        public String nome() { return nome; }
    }

    /**
     * O que um mes tem de um imposto, somado por origem. RECEITA, no lugar do imposto, e a base do PIS e da Cofins.
     *
     * @param credito verdadeiro no credito, falso no debito
     */
    public record Movimento(LocalDate competencia, String imposto, boolean credito, String origem, BigDecimal valor) {
    }

    /** Um valor que compoe a linha, para explicar o numero. */
    public record Parcela(String origem, boolean credito, BigDecimal valor) {
    }

    /**
     * @param noSimples   o imposto entra na guia do Simples Nacional: aparece so para informar, sem valor a recolher
     * @param estimativa  PIS e Cofins saem da receita e da aliquota do regime, e nao de cada produto
     */
    public record Linha(Imposto imposto, String nome, BigDecimal debitos, BigDecimal creditos,
                        BigDecimal saldoAnterior, BigDecimal recolher, BigDecimal credorTransportar, boolean noSimples,
                        boolean estimativa, List<Parcela> parcelas) {
    }

    public record Ajuste(int id, LocalDate competencia, Imposto imposto, boolean credito, BigDecimal valor,
                         String descricao, String origem, String usuario) {
    }

    /** O que os clientes retiveram nas notas de servico do mes e nao entra nas linhas acima. */
    public record Retido(BigDecimal irrf, BigDecimal csll, BigDecimal inss, BigDecimal iss) {
    }

    public record Mes(LocalDate competencia, String regime, BigDecimal totalRecolher, List<Linha> linhas,
                      List<Ajuste> ajustes, Retido retido, List<String> avisos) {
    }

    public record NovoAjuste(LocalDate competencia, Imposto imposto, boolean credito, BigDecimal valor,
                             String descricao) {
    }
}
