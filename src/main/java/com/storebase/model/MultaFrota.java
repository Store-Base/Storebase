package com.storebase.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public record MultaFrota(int id, int veiculoId, String placa, String numeroFrota, Integer motoristaId,
                         String motorista, String orgao, String autoInfracao, String codigoInfracao, String descricao,
                         String localInfracao, LocalDate dataInfracao, LocalDate dataNotificacao,
                         LocalDate prazoDefesa, LocalDate vencimentoPagamento, BigDecimal valor, Integer pontos,
                         String observacoes, Situacao situacao, LocalDate dataResolucao, BigDecimal valorPago,
                         String referenciaPagamento, LocalDateTime arquivadaEm, int revisao) {
    public enum Situacao { PENDENTE, EM_CONTESTACAO, PAGA, ANULADA }
    public enum Acao { CADASTRADA, EDITADA, CONTESTADA, RETORNOU_PENDENCIA, PAGAMENTO_REGISTRADO, ANULADA, ARQUIVADA, DESARQUIVADA }
    public enum Prazo { SEM_DATA, NO_PRAZO, PROXIMO, VENCIDO, ENCERRADO }
    public record Entrada(Integer veiculoId, Integer motoristaId, String orgao, String autoInfracao,
                          String codigoInfracao, String descricao, String localInfracao, LocalDate dataInfracao,
                          LocalDate dataNotificacao, LocalDate prazoDefesa, LocalDate vencimentoPagamento,
                          BigDecimal valor, Integer pontos, String observacoes, Integer revisao) {}
    public record Andamento(Acao acao, LocalDate data, String detalhe, BigDecimal valorPago,
                            String referenciaPagamento, Integer revisao) {}
    public record Evento(int id, Acao acao, Situacao situacao, LocalDate dataEvento, String detalhe,
                         LocalDateTime registradaEm, String usuario) {}
    public record VeiculoOpcao(int id, String placa, String numeroFrota, String marcaModelo, boolean ativo) {}
    public record MotoristaOpcao(int id, String nome, boolean ativo) {}
    public record Opcoes(List<VeiculoOpcao> veiculos, List<MotoristaOpcao> motoristas) {}
    public record Item(MultaFrota multa, Prazo defesa, Prazo pagamento) {}
    public record Resumo(long pendentes, long emContestacao, long prazosVencidos, long prazosProximos,
                         long pagas, long anuladas, BigDecimal valorEmAberto, BigDecimal totalPago) {}
    public record Painel(List<Item> registros, Resumo resumo) {}
}
