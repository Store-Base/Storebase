package com.storebase.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * Relatorio de vendas de um periodo.
 *
 * @param totalGeral         o que ficou na loja: subtotal menos desconto, mais impostos e juros, menos o devolvido
 * @param devolvido          devolucoes das vendas do periodo, mesmo que feitas depois dele
 * @param porPagamento       total por codigo da forma de pagamento. Venda sem forma entra em OUTROS
 * @param impostos           tributos cobrados por fora do preco
 * @param juros              so das vendas parceladas com taxa
 * @param diferenca          soma, com sinal, do que o total gravado tem a mais ou a menos que a conta da venda.
 *                           Vem de vendas gravadas por versoes antigas do sistema
 * @param clientesAtendidos  clientes diferentes, sem contar a venda avulsa
 * @param porDia             so os dias com venda, do mais antigo ao mais novo
 * @param clientes           do que mais comprou ao que menos comprou, sem a venda avulsa
 * @param produtos           do que mais faturou ao que menos faturou
 * @param vendas             da mais nova a mais antiga
 */
public record RelatorioVendas(int quantidadeTotal, BigDecimal totalGeral, Map<String, BigDecimal> porPagamento,
                              BigDecimal subtotal, BigDecimal desconto, BigDecimal impostos, BigDecimal juros, BigDecimal diferenca,
                              BigDecimal devolvido,
                              BigDecimal ticketMedio,
                              BigDecimal itensVendidos, int clientesAtendidos, List<Dia> porDia,
                              List<Grupo> pagamentos, List<Grupo> vendedores, List<ClienteTotal> clientes,
                              List<ProdutoTotal> produtos, List<Linha> vendas) {

    public record Dia(LocalDate data, int quantidade, BigDecimal total) {
    }

    /** @param chave codigo da forma de pagamento ou id do funcionario */
    public record Grupo(String chave, String nome, int quantidade, BigDecimal total) {
    }

    public record ClienteTotal(int id, String nome, String documento, int quantidade, BigDecimal total,
                               LocalDate ultimaCompra) {
    }

    /** @param total com o desconto do item ou a parte dele no desconto da venda; sem os impostos, os juros e o devolvido */
    public record ProdutoTotal(int id, String nome, String codigo, String categoria, BigDecimal quantidade, BigDecimal total) {
    }

    /**
     * @param cliente       nulo na venda avulsa
     * @param creditoUsado  parte do total paga com o credito do cliente
     * @param total         ja sem o devolvido, como quantidadeItens
     */
    public record Linha(int id, LocalDate data, String cliente, String documento, String vendedor,
                        String formaPagamento, int parcelas, BigDecimal quantidadeItens, BigDecimal subtotal,
                        BigDecimal desconto, BigDecimal impostos, BigDecimal juros, BigDecimal diferenca, BigDecimal total,
                        BigDecimal creditoUsado, BigDecimal devolvido, List<Item> itens) {
    }

    /** @param total com o desconto do item, mas sem dividir o desconto dado no total da venda */
    public record Item(String nome, String codigo, BigDecimal quantidade, BigDecimal quantidadeDevolvida, BigDecimal precoUnitario,
                       BigDecimal descontoUnitario, BigDecimal total) {
    }
}
