package com.storebase.model;

import java.math.BigDecimal;
import java.util.List;

/** Os numeros do mapa de clientes, do lucro por cliente, dos motivos de devolucao e do painel de TV. */
public final class Paineis {

    private Paineis() {}

    /** Somado: nao ha nome, documento nem endereco de ninguem. */
    public record Regiao(String uf, String cidade, String bairro, int clientes, int vendas, BigDecimal total) {
    }

    /**
     * @param custo       custo do que ficou com o cliente, mais o que voltou sem poder ser revendido
     * @param semCusto    quantos itens estao sem custo cadastrado: o lucro deles sai maior do que e
     */
    public record LucroCliente(Integer clienteId, String nome, int vendas, BigDecimal faturado, BigDecimal custo,
                               BigDecimal lucro, BigDecimal margem, int semCusto) {
    }

    public record Motivo(Integer id, String nome, boolean ativo) {
    }

    /** @param rotulo o motivo, o produto ou o fornecedor, conforme o agrupamento */
    public record LinhaDevolucao(String rotulo, int devolucoes, BigDecimal quantidade, BigDecimal valor) {
    }

    public record RelatorioDevolucoes(List<LinhaDevolucao> porMotivo, List<LinhaDevolucao> porProduto,
                                      List<LinhaDevolucao> porFornecedor) {
    }

    public record Item(String nome, BigDecimal quantidade, BigDecimal total) {
    }

    /**
     * @param metaMes nula quando a empresa nao tem meta no mes
     * @param horas   o total vendido hoje em cada hora com venda
     */
    public record PainelTv(int vendasHoje, BigDecimal totalHoje, int vendasMes, BigDecimal totalMes,
                           BigDecimal metaMes, List<Item> produtos, List<Item> vendedores, List<Item> horas,
                           int estoqueBaixo, int ordensAbertas, int ordensProntas) {
    }
}
