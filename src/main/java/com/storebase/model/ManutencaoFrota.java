package com.storebase.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public record ManutencaoFrota(int id, int veiculoId, String placa, String numeroFrota, int kmAtual,
                             boolean veiculoAtivo, Tipo tipo, Situacao situacao, String servico, String oficina,
                             LocalDate dataPrevista, Integer kmPrevisto, LocalDate dataInicio, LocalDate dataConclusao,
                             Integer kmRealizado, BigDecimal valorPrevisto, BigDecimal pecas, BigDecimal maoObra,
                             BigDecimal outros, BigDecimal total, String comprovante, String observacoes,
                             LocalDateTime canceladoEm, String motivoCancelamento, int revisao) {
    public enum Tipo { PREVENTIVA, CORRETIVA }
    public enum Situacao { PROGRAMADA, EM_ANDAMENTO, CONCLUIDA, CANCELADA }
    public enum Prazo { SEM_PRAZO, NO_PRAZO, PROXIMA, VENCIDA, ENCERRADA }
    public record Entrada(Integer veiculoId, Tipo tipo, Situacao situacao, String servico, String oficina,
                          LocalDate dataPrevista, Integer kmPrevisto, LocalDate dataInicio, LocalDate dataConclusao,
                          Integer kmRealizado, BigDecimal valorPrevisto, BigDecimal pecas, BigDecimal maoObra,
                          BigDecimal outros, String comprovante, String observacoes, Integer revisao) {}
    public record Cancelamento(String motivo, Integer revisao) {}
    public record VeiculoOpcao(int id, String placa, String numeroFrota, String marcaModelo, int km, boolean ativo) {}
    public record Item(ManutencaoFrota manutencao, Prazo prazo) {}
    public record Resumo(long programadas, long emAndamento, long vencidas, long proximas, long concluidas,
                         BigDecimal total, BigDecimal pecas, BigDecimal maoObra, BigDecimal outros) {}
    public record Painel(List<Item> registros, Resumo resumo) {}
}
