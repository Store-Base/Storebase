package com.storebase.model;

import java.time.LocalDate;
import java.util.List;

/** O arquivo simulado da EFD ICMS/IPI, com cada linha traduzida. Sem valor fiscal. */
public final class Sped {

    private Sped() {}

    public record Campo(String nome, String valor) {
    }

    public record Linha(int numero, String registro, String titulo, List<Campo> campos) {
    }

    /** @param grave algo que um validador recusaria; o resto e aviso */
    public record Conferencia(boolean grave, String mensagem) {
    }

    public record Arquivo(LocalDate competencia, String nome, String conteudo, List<Linha> linhas,
                          List<Conferencia> conferencias) {
    }
}
