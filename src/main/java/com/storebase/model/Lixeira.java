package com.storebase.model;

import com.storebase.model.RegistroAuditoria.Entidade;

import java.time.LocalDateTime;

/** O que foi excluido e ainda pode voltar. */
public final class Lixeira {

    private Lixeira() {}

    /**
     * @param data    nula nas exclusoes anteriores a Auditoria
     * @param quem    nulo quando nao se sabe
     */
    public record Item(Entidade entidade, int id, String descricao, LocalDateTime data, String quem) {
    }
}
