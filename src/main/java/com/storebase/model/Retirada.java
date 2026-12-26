package com.storebase.model;

import com.storebase.util.Qtd;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** O cliente que leva a compra em partes. */
public final class Retirada {

    private Retirada() {}

    /** @param pendente o que ainda esta reservado na loja */
    public record Saldo(int produtoId, String nome, BigDecimal vendida, BigDecimal devolvida, BigDecimal retirada, BigDecimal pendente) {
    }

    public record Item(int produtoId, String nome, @Qtd BigDecimal quantidade) {
    }

    public record Registro(int id, LocalDateTime data, String funcionario, String retiradoPor, String observacao,
                           boolean estornada, List<Item> itens) {
    }

    /** @param marcada o pedido de venda esta marcado para retirada em partes */
    public record Situacao(int vendaId, boolean marcada, List<Saldo> itens, List<Registro> retiradas) {
    }

    public record Aberta(int vendaId, String cliente, LocalDateTime data, BigDecimal vendida, BigDecimal pendente,
                         java.time.LocalDate dataEntrega) {
    }

    public record Pedido(String retiradoPor, String observacao, List<Item> itens) {
    }
}
