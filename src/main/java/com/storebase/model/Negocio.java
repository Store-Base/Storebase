package com.storebase.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Contas de consumo, marcos do negocio e datas comerciais. */
public final class Negocio {

    private Negocio() {}

    public record Consumo(int id, String nome, String unidade, BigDecimal limiteValor, BigDecimal limiteConsumo,
                          boolean ativa, List<Leitura> leituras) {
    }

    /**
     * @param competencia   primeiro dia do mes
     * @param anteriorValor o mesmo mes do ano anterior, quando lancado
     */
    public record Leitura(int id, LocalDate competencia, BigDecimal valor, BigDecimal consumo, Integer contaPagarId,
                          LocalDate vencimento, boolean paga, boolean cancelada, String observacao,
                          BigDecimal anteriorValor, BigDecimal anteriorConsumo) {
    }

    /**
     * @param competencia  AAAA-MM
     * @param contaPagarId liga a uma conta ja lancada, e o valor vem dela
     * @param vencimento   sem conta escolhida, lanca uma nova com este vencimento
     */
    public record NovaLeitura(String competencia, BigDecimal valor, BigDecimal consumo, Integer contaPagarId,
                              LocalDate vencimento, String observacao) {
    }

    public record ContaLivre(int id, String descricao, BigDecimal valor, LocalDate vencimento) {
    }

    public enum TipoMarco { VENDAS_VALOR, VENDAS_QUANTIDADE, CLIENTES, DATA }

    /** @param atual quanto ja foi alcancado; nulo no marco de data */
    public record Marco(int id, String nome, TipoMarco tipo, BigDecimal alvo, LocalDate data, LocalDate atingidoEm,
                        BigDecimal atual) {
    }

    /** MAES e PAIS caem no segundo domingo de maio e de agosto; BLACK_FRIDAY, depois da quarta quinta de novembro. */
    public enum Regra { FIXA, MAES, PAIS, PASCOA, BLACK_FRIDAY }

    /**
     * @param janela    quantos dias de venda, ate a data, contam no resultado
     * @param checklist um item por linha
     * @param proxima   o dia neste ano, ou no que vem se ja passou
     * @param tarefaId  a tarefa de preparo da proxima, quando criada
     */
    public record DataComercial(int id, String nome, Regra regra, Integer dia, Integer mes, int antecedencia,
                                int janela, String checklist, boolean ligada, Integer responsavelId,
                                LocalDate proxima, Integer tarefaId, Resultado ultima) {
    }

    /** As vendas da janela na ultima vez que a data passou, comparadas com o ano anterior a ela. */
    public record Resultado(LocalDate dia, int vendas, BigDecimal total, int vendasAntes, BigDecimal totalAntes) {
    }
}
