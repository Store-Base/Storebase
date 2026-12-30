package com.storebase.model;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Saída e retorno de um veículo da frota, com motorista, hodômetro, combustível e avarias. */
public record SaidaVeiculo(int id, int veiculoId, String placa, String numeroFrota, int kmAtual,
                           int motoristaId, String motoristaNome, Situacao situacao, String destino,
                           String finalidade, LocalDateTime saidaEm, LocalDateTime retornoPrevisto, int kmSaida,
                           Nivel combustivelSaida, String avariasSaida, LocalDateTime retornoEm, Integer kmRetorno,
                           Nivel combustivelRetorno, String avariasRetorno, Integer kmRodados, String observacoes,
                           LocalDateTime canceladoEm, String motivoCancelamento, int revisao) {
    public enum Situacao { EM_VIAGEM, RETORNADA, CANCELADA }
    public enum Nivel { VAZIO, UM_QUARTO, MEIO, TRES_QUARTOS, CHEIO }
    public enum Prazo { SEM_PREVISAO, NO_PRAZO, ATRASADA, ENCERRADA }

    public record Entrada(Integer veiculoId, Integer motoristaId, String destino, String finalidade,
                          LocalDateTime retornoPrevisto, Integer kmSaida, Nivel combustivelSaida,
                          String avariasSaida, String observacoes, Integer reservaId) {
        public Entrada(Integer veiculoId, Integer motoristaId, String destino, String finalidade,
                       LocalDateTime retornoPrevisto, Integer kmSaida, Nivel combustivelSaida,
                       String avariasSaida, String observacoes) {
            this(veiculoId, motoristaId, destino, finalidade, retornoPrevisto, kmSaida, combustivelSaida,
                 avariasSaida, observacoes, null);
        }
    }
    public record Edicao(String destino, String finalidade, LocalDateTime retornoPrevisto, String avariasSaida,
                         String observacoes, Integer revisao) {}
    public record Retorno(Integer kmRetorno, Nivel combustivelRetorno, String avariasRetorno, String observacoes,
                          Integer revisao) {}
    public record Cancelamento(String motivo, Integer revisao) {}

    public record VeiculoOpcao(int id, String placa, String numeroFrota, String marcaModelo, int km,
                               String situacao, boolean emViagem) {}
    public record MotoristaOpcao(int id, String nome, String categoria, LocalDate validade, boolean ativo,
                                 boolean emViagem) {}
    public record ReservaOpcao(int id, int veiculoId, int motoristaId, LocalDateTime inicio, LocalDateTime fim,
                               String destino, String finalidade) {}
    public record Opcoes(List<VeiculoOpcao> veiculos, List<MotoristaOpcao> motoristas, List<ReservaOpcao> reservas) {}

    public record Item(SaidaVeiculo saida, Prazo prazo, long minutos) {}
    public record Resumo(long emViagem, long atrasadas, long retornadas, long kmRodados, long comAvarias) {}
    public record Painel(List<Item> registros, Resumo resumo) {}
}
