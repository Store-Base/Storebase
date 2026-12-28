package com.storebase.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/** Quando cada tecnico faz cada ordem, na loja ou na casa do cliente. */
public final class AgendaTecnico {

    private AgendaTecnico() {}

    /**
     * @param inicio             nulo quando so o dia esta marcado
     * @param visita             fora da loja, com endereco
     * @param valorDeslocamento  o que se cobra pela ida
     * @param cobrado            o deslocamento ja virou linha da mao de obra
     */
    public record Agendamento(int id, int ordemId, String cliente, String equipamento, OrdemServico.Status status,
                              int tecnicoId, String tecnico, LocalDate data, LocalTime inicio, int minutos,
                              boolean visita, String endereco, BigDecimal km, BigDecimal valorDeslocamento,
                              boolean cobrado, String observacao) {
    }

    /** @param valorDeslocamento nulo calcula pelo km ou pela taxa de visita */
    public record Entrada(Integer ordemId, Integer tecnicoId, LocalDate data, LocalTime inicio, Integer minutos,
                          boolean visita, String endereco, BigDecimal km, BigDecimal valorDeslocamento,
                          String observacao) {
    }

    /** @param aviso sobrecarga ou horario em choque; nulo quando esta tudo certo */
    public record Salvo(int id, String aviso) {
    }

    public record Pessoa(int id, String nome, int minutosDia) {
    }

    public record Periodo(List<Pessoa> tecnicos, List<Agendamento> agendamentos) {
    }

    public record Limite(Integer minutosDia) {
    }

    /** O endereco do cadastro do cliente, para a visita. */
    public record Endereco(String endereco) {
    }

    public record Configuracao(Integer minutosDia, BigDecimal valorHora, BigDecimal valorKm, BigDecimal taxaVisita) {
    }
}
