package com.storebase.model;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

/** Tarefas e lembretes dos funcionarios, e o que mais da loja vence num dia. */
public final class Agenda {

    private Agenda() {}

    /** Ao que uma tarefa pode ser ligada. */
    public enum Vinculo { CLIENTE, FORNECEDOR, ORDEM_SERVICO, CONTA_PAGAR, CONTA_RECEBER, VENDA, PEDIDO_COMPRA, ASSINATURA }

    /**
     * @param hora            nula na tarefa do dia inteiro
     * @param lembreteMinutos quanto antes avisar; nulo, sem aviso
     * @param vinculo         nome do registro ligado, preenchido pelo servidor
     */
    public record Tarefa(int id, String titulo, String descricao, Integer responsavelId, String responsavel,
                         int criadaPorId, String criadaPor, LocalDate data, LocalTime hora, Integer lembreteMinutos,
                         Vinculo vinculoTipo, Integer vinculoId, String vinculo, LocalDateTime concluidaEm,
                         String concluidaPor) {
    }

    /** Conta ou ordem de servico que aparece no dia, sem ser uma tarefa. */
    public record Evento(Vinculo tipo, int id, LocalDate data, String titulo) {
    }

    public record Mes(List<Tarefa> tarefas, List<Tarefa> atrasadas, List<Evento> eventos,
                      List<Integracoes.Feriado> feriados) {
    }

    public record Opcao(int id, String nome) {
    }

    /**
     * @param tarefaParaColega quem nao e administrador tambem pode criar tarefa para outra pessoa
     * @param horaSemHorario   a que horas avisar das tarefas do dia inteiro
     */
    public record Configuracao(boolean tarefaParaColega, LocalTime horaSemHorario, boolean mostrarContas,
                               boolean mostrarOrdens) {
    }
}
