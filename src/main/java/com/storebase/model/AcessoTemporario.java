package com.storebase.model;

import com.storebase.security.Tela;

import java.time.LocalDateTime;

/** Uma tela emprestada a um funcionario por um tempo. */
public record AcessoTemporario(int id, int funcionarioId, String funcionario, Tela tela, LocalDateTime inicio,
                               LocalDateTime fim, String motivo, String liberadoPor, LocalDateTime encerradoEm,
                               boolean valendo) {

    /** @param minutos por quanto tempo, contando de agora */
    public record Pedido(Integer funcionarioId, Tela tela, Integer minutos, String motivo) {
    }

    /** O que quem recebeu precisa saber. */
    public record Meu(Tela tela, long segundos) {
    }
}
