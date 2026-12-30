package com.storebase.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public record Locacao(int id, int itemId, int clienteId, String itemCodigo, String itemNome, String clienteNome,
                      LocalDate inicio, LocalDate fim, BigDecimal diaria, BigDecimal caucao, BigDecimal valorPrevisto,
                      String observacoes, Situacao situacao, LocalDate retiradaEm, LocalDate encerradaEm,
                      BigDecimal valorAdicional, LocalDateTime registradaEm, int revisao) {
    public enum Situacao { RESERVADA, RETIRADA, DEVOLVIDA, CANCELADA }
    public enum Acao { RESERVADA, REAGENDADA, RETIRADA, PRORROGADA, DEVOLVIDA, CANCELADA }
    public record Item(int id, String codigo, String nome, String categoria, String descricao,
                       BigDecimal diaria, boolean ativo, int revisao, boolean ocupado) {}
    public record EntradaItem(String codigo, String nome, String categoria, String descricao, BigDecimal diaria,
                              Boolean ativo, Integer revisao) {}
    public record ClienteOpcao(int id, String nome) {}
    public record Disponibilidade(int id, String codigo, String nome, BigDecimal diaria, boolean disponivel) {}
    public record Entrada(Integer itemId, Integer clienteId, LocalDate inicio, LocalDate fim, BigDecimal caucao,
                          String observacoes) {}
    public record Andamento(Acao acao, LocalDate inicio, LocalDate fim, String detalhe, BigDecimal valorAdicional,
                            Integer revisao) {}
    public record Evento(int id, Acao acao, Situacao situacao, LocalDate inicio, LocalDate fim, String detalhe,
                         BigDecimal valorAdicional, LocalDateTime registradaEm, String usuario) {}
    public record Registro(Locacao locacao, boolean atrasada, boolean reservaExpirada) {}
    public record Resumo(long reservadas, long retiradas, long atrasadas, long expiradas, long devolvidas,
                         long canceladas, BigDecimal valorPrevistoEmAberto) {}
    public record Painel(List<Registro> registros, Resumo resumo) {}
}
