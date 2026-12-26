package com.storebase.model;

import com.storebase.util.Qtd;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** Producao simples: a receita diz o que entra num lote; produzir baixa a materia-prima e soma o produto final. */
public final class Producao {

    private Producao() {}

    public record Ingrediente(int produtoId, String nome, String unidade, BigDecimal quantidade, BigDecimal custo,
                              BigDecimal estoque) {
    }

    /**
     * @param rendimento      unidades que um lote renderia sem perda
     * @param perdaPercentual quanto do rendimento se perde
     * @param outrosCustos    gas, energia, mao de obra de um lote
     */
    public record Receita(int id, int produtoId, String produto, BigDecimal rendimento, BigDecimal perdaPercentual,
                          BigDecimal outrosCustos, String observacao, List<Ingrediente> itens) {
    }

    public record ReceitaEntrada(Integer produtoId, @Qtd BigDecimal rendimento, BigDecimal perdaPercentual,
                                 BigDecimal outrosCustos, String observacao, List<ItemEntrada> itens) {
    }

    public record ItemEntrada(int produtoId, @Qtd BigDecimal quantidade) {
    }

    public record Necessidade(int produtoId, String nome, String unidade, BigDecimal necessario, BigDecimal estoque, BigDecimal falta,
                              BigDecimal custo, BigDecimal total, Integer fornecedorId) {
    }

    /**
     * O que a producao vai gastar e render, antes de gravar.
     *
     * @param precoSugerido preco que mantem a margem atual com o custo novo; nulo sem margem para manter
     */
    public record Simulacao(List<Necessidade> materiais, BigDecimal quantidadePrevista, BigDecimal custoMateriais,
                            BigDecimal outrosCustos, BigDecimal custoUnitario, BigDecimal custoAtual,
                            BigDecimal precoAtual, BigDecimal precoSugerido) {
    }

    /**
     * @param quantidade o que de fato rendeu; nulo usa o previsto
     * @param novoPreco  preco de venda a aplicar ao produto; nulo nao muda
     */
    public record Pedido(Integer receitaId, int lotes, @Qtd BigDecimal quantidade, boolean atualizarCusto,
                         BigDecimal novoPreco) {
    }

    public record Feita(int id, String produto, LocalDateTime data, int lotes, BigDecimal quantidade,
                        BigDecimal custoMateriais, BigDecimal outrosCustos, BigDecimal custoUnitario,
                        String funcionario) {
    }
}
