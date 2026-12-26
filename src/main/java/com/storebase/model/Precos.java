package com.storebase.model;

import com.storebase.util.Qtd;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/** Calculadora, preco por horario, lucro na hora, ficha tecnica, repetidos e a curva de cada produto. */
public final class Precos {

    private Precos() {
    }

    /** @param dias de 1 (segunda) a 7 (domingo), sem separador */
    public record Horario(String dias, LocalTime inicio, LocalTime fim, BigDecimal preco) {
    }

    public record Ficha(String descricao, String especificacoes) {
    }

    /** @param desconto por unidade */
    public record ItemLucro(int produtoId, @Qtd BigDecimal quantidade, BigDecimal preco, BigDecimal desconto) {
    }

    /** @param desconto o da venda inteira, alem do desconto de cada item */
    public record PedidoLucro(List<ItemLucro> itens, BigDecimal desconto) {
    }

    /** @param lucro nulo quando o produto nao tem custo */
    public record LucroItem(int produtoId, String nome, BigDecimal lucro) {
    }

    /** @param lucro dos itens com custo, ja sem o desconto da venda */
    public record Lucro(BigDecimal lucro, int semCusto, List<LucroItem> itens) {
    }

    public record Repetido(int id, String nome, String codigo, BigDecimal precoVenda, BigDecimal quantidadeEstoque,
                           Integer modeloId) {
    }

    public record ConfiguracaoCurva(int dias, boolean cruzada) {
    }

    /** @param classe A, B, C, D (sem venda no periodo) ou NOVO */
    public record ClasseProduto(int produtoId, String classe, String classeLucro, String anterior,
                                LocalDate mudouEm) {
    }

    public record Curva(ConfiguracaoCurva configuracao, List<ClasseProduto> produtos) {
    }
}
