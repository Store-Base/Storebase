package com.storebase.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public final class Construcao {
    private Construcao() {}
    public enum Unidade { UNIDADE, METRO, METRO_QUADRADO, METRO_CUBICO }
    public enum Estado { ESTIMATIVA, ORCADA, CANCELADA }
    public record Material(int produtoId, Unidade unidade, BigDecimal rendimento, boolean ativo, int revisao) {}
    public record EntradaMaterial(Unidade unidade, BigDecimal rendimento, boolean ativo, int revisao) {}
    public record ProdutoOpcao(int id, String nome, String codigo, BigDecimal estoque, BigDecimal preco,
                               int casasQuantidade, Material material) {}
    public record ClienteOpcao(int id, String nome) {}
    public record PagamentoOpcao(String codigo, String nome) {}
    public record Opcoes(List<ClienteOpcao> clientes, List<ProdutoOpcao> materiais, List<PagamentoOpcao> pagamentos) {}
    public record EntradaItem(int produtoId, String ambiente, BigDecimal medida, int repeticoes, BigDecimal sobraPercentual) {}
    public record Calculo(int produtoId, String produto, String ambiente, Unidade unidade, BigDecimal rendimento,
                          BigDecimal medida, int repeticoes, BigDecimal sobraPercentual, BigDecimal medidaTotal,
                          BigDecimal quantidade, BigDecimal precoUnitario, BigDecimal subtotal,
                          BigDecimal estoque, boolean estoqueSuficiente) {}
    public record Item(int id, int obraId, int produtoId, String produto, String ambiente, Unidade unidade,
                       BigDecimal rendimento, BigDecimal medida, int repeticoes, BigDecimal sobraPercentual,
                       BigDecimal medidaTotal, BigDecimal quantidade, BigDecimal precoUnitario, BigDecimal subtotal) {}
    public record Obra(int id, int clienteId, String cliente, String nome, String endereco, String observacao,
                       Estado status, Integer orcamentoId, String statusOrcamento, String motivo,
                       LocalDateTime criadoEm, BigDecimal total, int revisao) {}
    public record Detalhe(Obra obra, List<Item> itens) {}
    public record EntradaObra(int clienteId, String nome, String endereco, String observacao, List<EntradaItem> itens, int revisao) {}
    public record Gerar(int revisao, String formaPagamento, int validadeDias) {}
    public record Cancelar(int revisao, String motivo) {}
}
