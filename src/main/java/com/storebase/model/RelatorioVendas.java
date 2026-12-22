package com.storebase.model;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * Relatorio de vendas de um periodo.
 *
 * @param totalGeral         o que os clientes pagaram: subtotal menos desconto, mais juros
 * @param porPagamento       total por codigo da forma de pagamento. Venda sem forma entra em OUTROS
 * @param clientesAtendidos  clientes diferentes, sem contar a venda avulsa
 * @param porDia             so os dias com venda, do mais antigo ao mais novo
 * @param clientes           do que mais comprou ao que menos comprou, sem a venda avulsa
 * @param produtos           do que mais faturou ao que menos faturou
 * @param vendas             da mais nova a mais antiga
 */
public record RelatorioVendas(int quantidadeTotal, double totalGeral, Map<String, Double> porPagamento,
                              double subtotal, double desconto, double juros, double ticketMedio,
                              int itensVendidos, int clientesAtendidos, List<Dia> porDia,
                              List<Grupo> pagamentos, List<Grupo> vendedores, List<ClienteTotal> clientes,
                              List<ProdutoTotal> produtos, List<Linha> vendas) {

    public record Dia(LocalDate data, int quantidade, double total) {
    }

    /** @param chave codigo da forma de pagamento ou id do funcionario */
    public record Grupo(String chave, String nome, int quantidade, double total) {
    }

    public record ClienteTotal(int id, String nome, String documento, int quantidade, double total,
                               LocalDate ultimaCompra) {
    }

    /** @param total com o desconto do item ou a parte dele no desconto da venda; sem os juros */
    public record ProdutoTotal(int id, String nome, String codigo, String categoria, int quantidade, double total) {
    }

    /** @param cliente nulo na venda avulsa */
    public record Linha(int id, LocalDate data, String cliente, String documento, String vendedor,
                        String formaPagamento, int parcelas, int quantidadeItens, double subtotal,
                        double desconto, double juros, double total, List<Item> itens) {
    }

    /** @param total com o desconto do item, mas sem dividir o desconto dado no total da venda */
    public record Item(String nome, String codigo, int quantidade, double precoUnitario,
                       double descontoUnitario, double total) {
    }
}
