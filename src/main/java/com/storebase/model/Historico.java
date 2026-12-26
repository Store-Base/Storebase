package com.storebase.model;

import java.time.LocalDateTime;
import java.util.List;

/** O historico das configuracoes. */
public final class Historico {

    private Historico() {}

    /**
     * @param antes, depois nulos quando o valor e secreto
     */
    public record Campo(String campo, Object antes, Object depois, boolean secreto) {
    }

    /** @param podeVoltar falso quando quem olha nao pode, ou quando o valor mudou de novo depois */
    public record Mudanca(long id, LocalDateTime data, String funcionario, String configuracao, List<Campo> campos,
                          String motivo, boolean podeVoltar) {
    }

    public record Volta(String motivo) {
    }
}
