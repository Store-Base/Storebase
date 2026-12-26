package com.storebase.model;

import com.storebase.util.Qtd;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Uma venda nao finalizada: o carrinho guardado para retomar depois.
 *
 * @param identificacao como reconhecer a venda sem cliente, como "moca da blusa"
 * @param valorItens    soma dos itens aos precos de quando foi guardada, sem desconto nem juros
 */
public record VendaEspera(int id, String identificacao, Integer clienteId, String cliente, String funcionario,
                          BigDecimal unidades, BigDecimal valorItens, LocalDateTime criadaEm,
                          LocalDateTime atualizadaEm, Conteudo conteudo) {

    /** O que a tela precisa para remontar o carrinho. Os descontos ficam como foram digitados. */
    public record Conteudo(Boolean entrega, String observacoes, String formaPagamento, Integer parcelas,
                           String taxaJuros, String desconto, Boolean descontoEmPercentual, List<Item> itens) {
    }

    public record Item(int produtoId, @Qtd BigDecimal quantidade, String desconto, Boolean descontoEmPercentual, String cfop,
                       String cst) {
    }

    public record Pedido(Integer clienteId, String identificacao, Conteudo conteudo) {
    }
}
