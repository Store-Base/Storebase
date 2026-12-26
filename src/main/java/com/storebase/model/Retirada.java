package com.storebase.model;

import java.time.LocalDateTime;
import java.util.List;

/** O cliente que leva a compra em partes. */
public final class Retirada {

    private Retirada() {}

    /** @param pendente o que ainda esta reservado na loja */
    public record Saldo(int produtoId, String nome, int vendida, int devolvida, int retirada, int pendente) {
    }

    public record Item(int produtoId, String nome, int quantidade) {
    }

    public record Registro(int id, LocalDateTime data, String funcionario, String retiradoPor, String observacao,
                           boolean estornada, List<Item> itens) {
    }

    /** @param marcada o pedido de venda esta marcado para retirada em partes */
    public record Situacao(int vendaId, boolean marcada, List<Saldo> itens, List<Registro> retiradas) {
    }

    public record Aberta(int vendaId, String cliente, LocalDateTime data, int vendida, int pendente) {
    }

    public record Pedido(String retiradoPor, String observacao, List<Item> itens) {
    }
}
