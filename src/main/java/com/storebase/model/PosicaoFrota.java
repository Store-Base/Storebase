package com.storebase.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Posição declarada por um funcionário, não telemetria ou localização em tempo real. */
public record PosicaoFrota(int id, int veiculoId, String uf, String cidade, String endereco, BigDecimal latitude,
                           BigDecimal longitude, String observacoes, LocalDateTime registradaEm,
                           LocalDateTime canceladaEm, String motivoCancelamento) {
    public record Entrada(Integer veiculoId, String uf, String cidade, String endereco, BigDecimal latitude,
                          BigDecimal longitude, String observacoes) {}
    public record Cancelamento(String motivo) {}
    public record VeiculoMapa(int id, String placa, String numeroFrota, String marcaModelo, String situacao,
                             String localCadastro, String destinoViagem, LocalDateTime saidaEm,
                             PosicaoFrota ultimaPosicao) {}
}
