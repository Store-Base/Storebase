package com.storebase.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Veículos de clientes (não a frota da empresa) e a recepção de uma ordem de serviço. */
public final class Oficina {
    private Oficina() {}
    public enum Combustivel { VAZIO, UM_QUARTO, METADE, TRES_QUARTOS, CHEIO, NAO_VERIFICADO }
    public enum Conferencia { OK, ATENCAO, NAO_VERIFICADO }

    public record Veiculo(int id, int clienteId, String cliente, String placa, String marcaModelo, Integer ano,
                          int km, String observacoes, LocalDate revisaoData, Integer revisaoKm, boolean ativo,
                          int revisao, boolean revisaoPendente, boolean emAtendimento) {}
    public record EntradaVeiculo(Integer clienteId, String placa, String marcaModelo, Integer ano,
                                 Integer km, String observacoes, LocalDate revisaoData, Integer revisaoKm,
                                 Boolean ativo, Integer revisao) {}
    public record ClienteOpcao(int id, String nome) {}
    public record EntradaAtendimento(Integer veiculoId, Integer kmEntrada, Combustivel combustivel,
                                      Conferencia carroceria, Conferencia pneus, Conferencia luzes,
                                      String vistoria, String defeito, Integer tecnicoId, LocalDate previsao) {}
    public record Atendimento(int ordemId, int veiculoId, String placa, String marcaModelo, int kmEntrada,
                               Combustivel combustivel, Conferencia carroceria, Conferencia pneus, Conferencia luzes,
                               String vistoria, String recebidoPor, LocalDateTime recebidoEm,
                               String cliente, String defeito, String tecnico, LocalDate previsao,
                               OrdemServico.Status status, OrdemServico.Aprovacao aprovacao, LocalDateTime encerradaEm,
                               BigDecimal total, LocalDate garantiaAte) {}
    public record Painel(List<Atendimento> atendimentos, long abertas, long prontas, long atrasadas,
                         long aguardandoAprovacao, long revisoesPendentes) {}
}
