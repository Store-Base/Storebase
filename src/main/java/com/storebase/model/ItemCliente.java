package com.storebase.model;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** O que o cliente traz para o atendimento: um veiculo, um aparelho ou o que a empresa cadastrar. */
public record ItemCliente(int id, int clienteId, String cliente, int tipoId, String tipo, String identificacaoRotulo,
                          String descricao, String identificacao, String observacoes, List<Valor> campos) {

    /** Um campo proprio do tipo, preenchido neste item. */
    public record Valor(int campoId, String nome, String valor) {
    }

    public record Entrada(Integer clienteId, Integer tipoId, String descricao, String identificacao,
                          String observacoes, List<Valor> campos) {
    }

    /**
     * @param vistoria o que conferir na entrada e na saida, um item por linha
     */
    public record Tipo(int id, String nome, String identificacao, String vistoria, List<Campo> campos) {
    }

    /** @param id zero no campo novo */
    public record Campo(int id, String nome) {
    }

    public record Lembrete(int id, LocalDate data, String texto, LocalDateTime feitoEm, String feitoPor) {
    }

    public record NovoLembrete(LocalDate data, String texto) {
    }

    /** @param garantiaAte nulo sem garantia ou antes da entrega */
    public record Atendimento(int ordemId, LocalDateTime abertaEm, LocalDateTime encerradaEm, String status,
                              String defeito, String servico, LocalDate garantiaAte) {
    }

    public record Ficha(ItemCliente item, List<Atendimento> atendimentos, List<Lembrete> lembretes) {
    }

    public ItemCliente com(List<Valor> valores) {
        return new ItemCliente(id, clienteId, cliente, tipoId, tipo, identificacaoRotulo, descricao, identificacao,
                observacoes, valores);
    }
}
