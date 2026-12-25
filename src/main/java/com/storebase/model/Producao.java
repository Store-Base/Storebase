package com.storebase.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** Producao simples: a receita diz o que entra num lote; produzir baixa a materia-prima e soma o produto final. */
public final class Producao {

    private Producao() {}

    public record Ingrediente(int produtoId, String nome, String unidade, int quantidade, BigDecimal custo,
                              int estoque) {
    }

    /**
     * @param rendimento      unidades que um lote renderia sem perda
     * @param perdaPercentual quanto do rendimento se perde
     * @param outrosCustos    gas, energia, mao de obra de um lote
     */
    public record Receita(int id, int produtoId, String produto, int rendimento, BigDecimal perdaPercentual,
                          BigDecimal outrosCustos, String observacao, List<Ingrediente> itens) {
    }

    public record ReceitaEntrada(Integer produtoId, Integer rendimento, BigDecimal perdaPercentual,
                                 BigDecimal outrosCustos, String observacao, List<ItemEntrada> itens) {
    }

    public record ItemEntrada(int produtoId, int quantidade) {
    }

    public record Necessidade(int produtoId, String nome, String unidade, int necessario, int estoque, int falta,
                              BigDecimal custo, BigDecimal total, Integer fornecedorId) {
    }

    /**
     * O que a producao vai gastar e render, antes de gravar.
     *
     * @param precoSugerido preco que mantem a margem atual com o custo novo; nulo sem margem para manter
     */
    public record Simulacao(List<Necessidade> materiais, int quantidadePrevista, BigDecimal custoMateriais,
                            BigDecimal outrosCustos, BigDecimal custoUnitario, BigDecimal custoAtual,
                            BigDecimal precoAtual, BigDecimal precoSugerido) {
    }

    /**
     * @param quantidade o que de fato rendeu; nulo usa o previsto
     * @param novoPreco  preco de venda a aplicar ao produto; nulo nao muda
     */
    public record Pedido(Integer receitaId, int lotes, Integer quantidade, boolean atualizarCusto,
                         BigDecimal novoPreco) {
    }

    public record Feita(int id, String produto, LocalDateTime data, int lotes, int quantidade,
                        BigDecimal custoMateriais, BigDecimal outrosCustos, BigDecimal custoUnitario,
                        String funcionario) {
    }
}
