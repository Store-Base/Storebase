package com.storebase.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public record Abastecimento(int id, int veiculoId, Integer motoristaId, String motorista, LocalDate data, int km,
                            String combustivel, BigDecimal litros, BigDecimal precoLitro, BigDecimal total, boolean tanqueCheio,
                            String posto, String comprovante, String observacoes, LocalDateTime canceladoEm, String motivoCancelamento) {
    public record Entrada(Integer veiculoId, Integer motoristaId, LocalDate data, Integer km, String combustivel,
                          BigDecimal litros, BigDecimal precoLitro, Boolean tanqueCheio, String posto, String comprovante,
                          String observacoes) {}
    public record Cancelamento(String motivo) {}
    public record VeiculoOpcao(int id, String placa, String numeroFrota, String marcaModelo, int km,
                              String combustivel, Integer tanqueLitros, boolean ativo) {}
    public record MotoristaOpcao(int id, String nome) {}
    public record Opcoes(List<VeiculoOpcao> veiculos, List<MotoristaOpcao> motoristas) {}
    public record Resumo(long quantidade, BigDecimal litros, BigDecimal gasto, BigDecimal precoMedio,
                         long kmMedidos, BigDecimal litrosMedidos, long ciclos, BigDecimal kmPorLitro, BigDecimal custoPorKm) {}
    public record Historico(List<Abastecimento> registros, Resumo resumo) {}
}
