package com.storebase.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Os registros das analises: explicacao de um numero, previsao de falta, horarios, calendario e retrospectiva. */
public final class Analise {

    private Analise() {}

    /**
     * Uma venda que compoe um numero.
     *
     * @param total       o valor gravado na venda, com desconto, impostos somados e juros
     * @param quantidade  unidades que ficaram com o cliente: do produto pedido, ou de todos
     * @param valorItens  quantidade vezes o preco do produto pedido, sem desconto
     * @param valorRateado com produto, o mesmo com o desconto dividido; com forma de pagamento, a parte dela
     */
    public record VendaDoNumero(int id, LocalDate data, String cliente, String vendedor, BigDecimal subtotal,
                                BigDecimal desconto, BigDecimal impostos, BigDecimal juros, BigDecimal diferenca,
                                BigDecimal total, BigDecimal devolvido, BigDecimal quantidade, BigDecimal valorItens,
                                BigDecimal valorRateado) {
    }

    /** O que se sabe de um produto para prever quando ele acaba. */
    public record ConsumoProduto(int produtoId, String nome, String codigo, BigDecimal estoque, BigDecimal estoqueMinimo,
                                 BigDecimal custo, BigDecimal saidas, int diasComSaida, LocalDate inicioHistorico,
                                 Integer fornecedorId, String fornecedor, Integer prazoInformado,
                                 Integer prazoMedido, BigDecimal jaPedido) {
    }

    /**
     * @param porDia       media de unidades que saem por dia; nulo com poucos dados
     * @param diasRestantes dias ate zerar nesse ritmo; nulo sem previsao
     * @param acabaEm      nulo sem previsao
     * @param origemPrazo  INFORMADO, MEDIDO ou PADRAO
     * @param comprar      sugestao de compra; nulo com poucos dados
     * @param situacao     EM_FALTA, COMPRAR_JA, COMPRAR_EM_BREVE, A_CAMINHO, TRANQUILO ou DADOS_INSUFICIENTES
     */
    public record Previsao(int produtoId, String nome, String codigo, BigDecimal estoque, BigDecimal estoqueMinimo,
                           BigDecimal custo, BigDecimal saidas, int diasObservados, int diasComSaida, BigDecimal porDia,
                           Integer diasRestantes, LocalDate acabaEm, Integer fornecedorId, String fornecedor,
                           int prazo, String origemPrazo, BigDecimal jaPedido, BigDecimal comprar, String situacao) {
    }

    public record PrazoFornecedor(Integer dias) {
    }

    /** @param dia 1 e segunda e 7 e domingo */
    public record Horario(int dia, int hora, int quantidade, BigDecimal total) {
    }

    /**
     * @param tipo     RECEBER, CARTAO, PAGAR, FATURA ou FIXA
     * @param entrada  verdadeiro quando o dinheiro entra
     * @param pendente o que ainda falta receber ou pagar
     */
    public record Vencimento(LocalDate data, String tipo, boolean entrada, String descricao, BigDecimal valor,
                             BigDecimal pendente) {
    }

    /** @param saldoPrevisto no fim do dia; nulo nos dias que ja passaram */
    public record DiaFinanceiro(LocalDate data, BigDecimal entradas, BigDecimal saidas, BigDecimal saldoPrevisto,
                                List<Vencimento> vencimentos) {
    }

    /**
     * @param temContas       ha conta bancaria cadastrada; sem ela o saldo parte de zero
     * @param atrasadoReceber vencido antes de hoje e nao recebido, fora do saldo previsto
     */
    public record CalendarioFinanceiro(boolean temContas, BigDecimal saldoHoje, BigDecimal atrasadoReceber,
                                       BigDecimal atrasadoPagar, List<DiaFinanceiro> dias) {
    }

    public record MesComparado(int mes, BigDecimal total, int quantidade, BigDecimal anterior,
                               int quantidadeAnterior) {
    }

    public record Destaque(String nome, BigDecimal quantidade, BigDecimal total, BigDecimal anterior) {
    }

    public record Resumo(BigDecimal total, int quantidade, BigDecimal ticketMedio, int clientes, BigDecimal unidades) {
    }

    /** @param ate ultimo dia contado; o ano anterior vai ate o mesmo dia */
    public record Retrospectiva(int ano, LocalDate ate, Resumo atual, Resumo anterior, List<MesComparado> meses,
                                List<Destaque> produtos, List<Destaque> clientes) {
    }
}
