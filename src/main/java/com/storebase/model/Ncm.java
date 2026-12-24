package com.storebase.model;

import java.time.LocalDateTime;

/** Um codigo de oito digitos da tabela NCM. */
public record Ncm(String codigo, String descricao) {

    /** @param atualizadaEm nulo enquanto a tabela nao foi baixada */
    public record Situacao(int quantidade, LocalDateTime atualizadaEm) {
    }

    /** @param motivo por que o NCM do produto precisa de revisao */
    public record Problema(int produtoId, String nome, String codigo, String ncm, String motivo) {
    }
}
