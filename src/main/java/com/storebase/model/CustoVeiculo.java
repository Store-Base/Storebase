package com.storebase.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Consolidação de custos operacionais por veículo e por km, com referência e desvalorização FIPE separadas. */
public record CustoVeiculo(int posicao, int veiculoId, String placa, String numeroFrota, String marcaModelo,
                           String situacao, int kmAtual, long abastecimentos, BigDecimal litros,
                           BigDecimal combustivel, long manutencoes, BigDecimal pecas, BigDecimal maoObra,
                           BigDecimal outros, BigDecimal manutencao, BigDecimal operacional,
                           BigDecimal participacao, long kmRodados, BigDecimal custoPorKm,
                           BigDecimal fipeAnterior, BigDecimal fipeAtual, String mesReferenciaFipe,
                           BigDecimal variacaoFipe, BigDecimal desvalorizacaoFipe) {
    public enum OrigemFipe { MANUAL, BRASILAPI }

    public record VeiculoOpcao(int id, String placa, String numeroFrota, String marcaModelo, Integer anoModelo,
                               String combustivel, int km, String situacao) {}
    public record GastoCombustivel(int veiculoId, LocalDate data, int km, BigDecimal litros, BigDecimal total) {}
    public record GastoManutencao(int veiculoId, LocalDate data, int km, BigDecimal pecas, BigDecimal maoObra,
                                  BigDecimal outros) {}
    public record TrechoViagem(int veiculoId, LocalDate data, int kmSaida, int kmRetorno) {}

    public record AvaliacaoFipe(int id, int veiculoId, String placa, String numeroFrota, String codigoFipe,
                                String mesReferencia, LocalDate dataReferencia, BigDecimal valor,
                                OrigemFipe origem, String observacoes, LocalDateTime canceladoEm,
                                String motivoCancelamento, int revisao) {}
    public record EntradaFipe(Integer veiculoId, String codigoFipe, String mesReferencia, LocalDate dataReferencia,
                              BigDecimal valor, OrigemFipe origem, String observacoes) {}
    public record CancelamentoFipe(String motivo, Integer revisao) {}
    public record CotacaoFipe(String codigoFipe, String marca, String modelo, int anoModelo, String combustivel,
                              String mesReferencia, BigDecimal valor) {}

    public record MesCusto(String mes, BigDecimal combustivel, BigDecimal manutencao, BigDecimal operacional,
                           long kmRodados, BigDecimal custoPorKm) {}
    public record Resumo(BigDecimal combustivel, BigDecimal manutencao, BigDecimal pecas, BigDecimal maoObra,
                         BigDecimal outros, BigDecimal operacional, BigDecimal litros, long abastecimentos,
                         long manutencoes, long kmRodados, BigDecimal custoPorKm, BigDecimal fipeAtualTotal,
                         BigDecimal desvalorizacaoFipe, long avaliadosFipe) {}
    public record Painel(List<CustoVeiculo> registros, List<MesCusto> evolucao, List<AvaliacaoFipe> avaliacoes,
                         Resumo resumo) {}
}
