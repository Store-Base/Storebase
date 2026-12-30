package com.storebase.model;

import java.time.LocalDateTime;
import java.util.List;

/** Agendamento de um veículo e de um motorista. A reserva não representa uma viagem efetivamente iniciada. */
public record ReservaVeiculo(int id, int veiculoId, String placa, String numeroFrota, int motoristaId,
                             String motoristaNome, int solicitanteId, String solicitanteNome,
                             LocalDateTime inicio, LocalDateTime fim, String destino, String finalidade,
                             String observacoes, Situacao situacao, Integer saidaId, SaidaVeiculo.Situacao saidaSituacao,
                             LocalDateTime criadaEm, LocalDateTime canceladaEm, String motivoCancelamento, int revisao) {
    public enum Situacao { AGENDADA, UTILIZADA, CANCELADA }
    public enum Prazo { FUTURA, EM_HORARIO, VENCIDA, ENCERRADA }
    public enum Acao { CADASTRO, EDICAO, UTILIZACAO, CANCELAMENTO }
    public record Entrada(Integer veiculoId, Integer motoristaId, Integer solicitanteId, LocalDateTime inicio,
                          LocalDateTime fim, String destino, String finalidade, String observacoes) {}
    /** IDs do veículo e do motorista permanecem fixos; cancelar e recriar preserva a cadeia histórica. */
    public record Edicao(Integer solicitanteId, LocalDateTime inicio, LocalDateTime fim, String destino,
                         String finalidade, String observacoes, Integer revisao) {}
    public record Cancelamento(String motivo, Integer revisao) {}
    public record FuncionarioOpcao(int id, String nome) {}
    public record Opcoes(List<SaidaVeiculo.VeiculoOpcao> veiculos, List<SaidaVeiculo.MotoristaOpcao> motoristas,
                         List<FuncionarioOpcao> funcionarios, Integer funcionarioAtual) {}
    public record Evento(int id, Acao acao, Situacao situacao, LocalDateTime inicio, LocalDateTime fim,
                         String solicitanteNome, String destino, String finalidade, String observacoes,
                         Integer saidaId, String motivo, String usuarioNome, LocalDateTime registradaEm) {}
    public record Item(ReservaVeiculo reserva, Prazo prazo) {}
    public record Resumo(long futuras, long emHorario, long vencidas, long utilizadas, long canceladas) {}
    public record Painel(List<Item> registros, Resumo resumo) {}
}
