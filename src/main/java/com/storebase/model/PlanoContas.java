package com.storebase.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** O plano de contas e o demonstrativo de resultado (DRE) que sai dele. */
public final class PlanoContas {

    private PlanoContas() {}

    /** @param grupo verdadeiro, so organiza; falso, e um tipo que se escolhe nas telas */
    public record Conta(int id, int codigo, String nome, Integer paiId, boolean grupo, boolean ativo) {
    }

    /** O tipo automatico de cada situacao; todos obrigatorios. */
    public record Configuracao(Integer vendaVista, Integer vendaPrazo, Integer devolucao, Integer custoVendido,
                               Integer compraMercadoria, Integer servico, Integer contaReceber, Integer contaPagar,
                               Integer jurosRecebidos, Integer descontoConcedido, Integer jurosPagos,
                               Integer descontoObtido) {

        public List<Integer> tipos() {
            return java.util.Arrays.asList(vendaVista, vendaPrazo, devolucao, custoVendido, compraMercadoria, servico,
                    contaReceber, contaPagar, jurosRecebidos, descontoConcedido, jurosPagos, descontoObtido);
        }
    }

    /** O tipo proprio de uma forma de pagamento; nulo, vale o de venda a vista ou a prazo. */
    public record TipoDaForma(String forma, String nome, boolean aPrazo, Integer planoContaId) {
    }

    /** Um termo soma (1) ou subtrai (-1) um grupo, um tipo ou uma linha de cima, pela posicao dela (de 0). */
    public record Termo(int sinal, Integer contaId, Integer linha) {
    }

    public record Linha(String nome, List<Termo> termos) {
    }

    /** O tipo e o mes de um lancamento ja gravado. */
    public record Classificacao(Integer planoContaId, String competencia) {
    }

    /** Um valor que entra no DRE, com de onde veio. */
    public record Lancamento(LocalDate data, int contaId, BigDecimal valor, String origem, int documentoId,
                             String descricao) {
    }

    /** @param valores um por mes, na ordem de {@link Dre#meses} */
    public record LinhaDre(String nome, Integer contaId, Integer codigo, int nivel, boolean grupo,
                           List<BigDecimal> valores, BigDecimal total, List<Termo> termos) {
    }

    /**
     * @param contas  a arvore com os valores; so entram os tipos ativos ou com valor
     * @param linhas  as linhas calculadas
     * @param compras compras de mercadoria fora da conta por faturamento; vazio por pagamento
     */
    public record Dre(List<String> meses, List<LinhaDre> contas, List<LinhaDre> linhas, List<BigDecimal> compras) {
    }
}
