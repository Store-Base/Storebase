package com.storebase.model;

import java.time.LocalDate;
import java.util.List;

/** Cadastro da frota, independente do acesso de funcionários ao sistema. */
public record Motorista(int id, String nome, String cpf, String telefone, String cnh, String categoria,
                        LocalDate validade, boolean ear, boolean ativo, int revisao, List<Documento> documentos) {
    public record Documento(String nome, LocalDate validade) {}

    public record Entrada(String nome, String cpf, String telefone, String cnh, String categoria,
                          LocalDate validade, Boolean ear, Boolean ativo, Integer revisao, List<Documento> documentos) {}

    public enum Prazo {
        VENCIDO, A_VENCER, EM_DIA;

        public static Prazo em(LocalDate validade, LocalDate hoje) {
            if (validade.isBefore(hoje)) return VENCIDO;
            return validade.isAfter(hoje.plusDays(30)) ? EM_DIA : A_VENCER;
        }
    }

    /** Na listagem, só o final da CNH e a primeira pendência por motorista. */
    public record Resumo(int id, String nome, String finalCnh, String categoria, LocalDate validade,
                         boolean ear, boolean ativo, Documento primeiro, Prazo prazo) {}
}
