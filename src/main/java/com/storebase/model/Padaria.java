package com.storebase.model;

import com.storebase.util.Qtd;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public final class Padaria {
    private Padaria() {}
    public enum EstadoFornada { PROGRAMADA, EM_PRODUCAO, PRODUZIDA, CANCELADA }
    public enum EstadoEncomenda {
        SOLICITADA, CONFIRMADA, EM_PRODUCAO, PRONTA, ENTREGUE, CANCELADA;
        public boolean encerrada() { return this==ENTREGUE || this==CANCELADA; }
        public boolean avanca(EstadoEncomenda destino) {
            return switch(this) {
                case SOLICITADA -> destino==CONFIRMADA;
                case CONFIRMADA -> destino==EM_PRODUCAO;
                case EM_PRODUCAO -> destino==PRONTA;
                case PRONTA -> destino==ENTREGUE;
                default -> false;
            };
        }
    }
    public record Fornada(int id,Integer receitaId,int produtoId,String produto,LocalDateTime previstaEm,int lotes,
                          BigDecimal rendimentoPrevisto,String observacao,EstadoFornada status,Integer producaoId,
                          BigDecimal rendimentoReal,LocalDateTime produzidaEm,LocalDate validade,
                          LocalDateTime conferidaEm,String conferencia,String motivo,int revisao) {}
    public record EntradaFornada(int receitaId,LocalDateTime previstaEm,int lotes,String observacao) {}
    public record Produzir(int revisao,@Qtd BigDecimal rendimentoReal,LocalDate validade) {}
    public record AlterarFornada(int revisao,EstadoFornada destino,String motivo) {}
    public record ConferirValidade(int revisao,String observacao) {}
    public record Encomenda(int id,int orcamentoId,LocalDateTime retiradaEm,String descricao,String personalizacao,
                            EstadoEncomenda status,LocalDateTime entregueEm,String motivo,int revisao,
                            String comprador,String statusOrcamento,int versaoOrcamento,BigDecimal valorOrcamento,
                            LocalDate venceEm,Integer vendaId,BigDecimal valorVenda,boolean vendaCancelada) {}
    public record EntradaEncomenda(int orcamentoId,LocalDateTime retiradaEm,String descricao,String personalizacao) {}
    public record Remarcar(int revisao,LocalDateTime retiradaEm,String descricao,String personalizacao) {}
    public record AlterarEncomenda(int revisao,EstadoEncomenda destino,String motivo) {}
}
