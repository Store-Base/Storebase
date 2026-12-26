package com.storebase.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Os simuladores fiscais: regime, reforma, preco por estado e novidades. Tudo e estimativa. */
public final class Simulador {

    private Simulador() {}

    public record Parametro(String codigo, int ano, BigDecimal valor, String descricao, String fonte, String url,
                            LocalDate conferidoEm, boolean estimativa) {
    }

    public record FaixaSimples(int anexo, int ano, int faixa, BigDecimal ate, BigDecimal aliquota,
                               BigDecimal deduzir, String fonte, String url, LocalDate conferidoEm) {
    }

    public record Parametros(List<Parametro> valores, List<FaixaSimples> simples) {
    }

    public record BaseSimulacao(BigDecimal receita, BigDecimal avulsas, BigDecimal custo, BigDecimal despesas,
                                int mesesComVenda) {
    }

    /** O que a tela traz preenchido: os ultimos 12 meses do sistema e o cadastro da empresa. */
    public record Ponto(BigDecimal receita, BigDecimal custo, BigDecimal despesas, int mesesComVenda, String uf,
                        String regime, BigDecimal aliquotaIcms) {
    }

    public enum Atividade { COMERCIO, INDUSTRIA, SERVICOS, SERVICOS_ANEXO_IV, SERVICOS_FATOR_R }

    /**
     * Valores de um ano. Os percentuais vao de 0 a 100.
     *
     * @param despesas   fora a folha
     * @param comCredito quanto das compras da credito de imposto
     * @param terceiros  Sesc, Senac, salario-educacao e afins sobre os salarios
     */
    public record EntradaRegime(int ano, Atividade atividade, BigDecimal receita, BigDecimal custo,
                                BigDecimal despesas, BigDecimal salarios, BigDecimal proLabore, BigDecimal rat,
                                BigDecimal terceiros, BigDecimal icms, BigDecimal iss, BigDecimal comCredito,
                                List<BigDecimal> crescimentos) {
    }

    /** Uma parcela do total, com a conta por extenso. */
    public record Linha(String nome, BigDecimal valor, String conta) {
    }

    public record Regime(String codigo, String nome, boolean permitido, String motivo, BigDecimal total,
                         BigDecimal percentual, BigDecimal sobra, List<Linha> linhas, List<String> avisos) {
    }

    /** @param totais na ordem MEI, Simples, Presumido, Real; nulo onde o regime nao e permitido */
    public record Cenario(BigDecimal crescimento, BigDecimal receita, List<BigDecimal> totais) {
    }

    public record ResultadoRegime(List<Regime> regimes, String menor, List<Cenario> cenarios) {
    }

    public record ProdutoFiscal(int id, String codigo, String nome, String categoria, String ncm, int origem,
                                BigDecimal preco, BigDecimal custo, BigDecimal vendidos, BigDecimal icms,
                                BigDecimal reducao) {
    }

    /**
     * @param preco    o que o cliente paga, com tudo
     * @param ibsCbs   IBS e CBS dentro desse preco
     * @param credito  IBS e CBS que a compra devolve
     * @param lucro    por unidade, depois dos impostos da venda e do custo
     * @param variacao do preco contra o de hoje, em %
     */
    public record AnoProduto(int ano, BigDecimal preco, BigDecimal icms, BigDecimal ibsCbs, BigDecimal credito,
                             BigDecimal lucro, BigDecimal variacao) {
    }

    public record LinhaReforma(int produtoId, String codigo, String nome, String categoria, BigDecimal vendidos,
                               List<AnoProduto> anos) {
    }

    public record CategoriaReforma(String categoria, int produtos, List<BigDecimal> variacoes) {
    }

    public record Reforma(String regime, String modo, List<Integer> anos, List<LinhaReforma> produtos,
                          List<CategoriaReforma> categorias, List<String> avisos) {
    }

    public record PrecoUf(int produtoId, String codigo, String nome, BigDecimal preco, BigDecimal icmsOrigem,
                          BigDecimal icmsDestino, BigDecimal precoDestino, BigDecimal variacao) {
    }

    public record PrecosUf(String origem, String destino, boolean contribuinte, List<PrecoUf> produtos,
                           List<String> avisos) {
    }

    public record PedidoTabela(String nome, String uf, boolean contribuinte, BigDecimal frete) {
    }

    public record ItemTabela(String codigo, String nome, BigDecimal preco) {
    }

    public record TabelaUf(int id, String nome, String uf, boolean contribuinte, BigDecimal frete,
                           LocalDateTime criadaEm, int produtos) {
    }

    /** O cadastro que a novidade atinge, com quantos registros olhar. */
    public record Afetado(String codigo, String nome, Integer quantidade, String caminho) {
    }

    public record Novidade(int id, String titulo, String resumo, LocalDate vigencia, String fonte, String url,
                           boolean oficial, LocalDate conferidoEm, List<Afetado> afetados, LocalDate prazo,
                           String prazoTitulo, boolean naAgenda, boolean daEmpresa) {
    }

    public record NovaNovidade(String titulo, String resumo, LocalDate vigencia, String fonte, String url,
                               LocalDate prazo) {
    }
}
