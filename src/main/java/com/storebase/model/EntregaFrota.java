package com.storebase.model;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Controle operacional; não movimenta estoque, caixa ou documentos fiscais. */
public record EntregaFrota(int id, Integer pedidoId, String destinatario, String endereco, LocalDate previsao,
                           String observacoes, Situacao situacao, Integer saidaId, String placa, String motorista,
                           String recebidaPor, String motivo, LocalDateTime encerradaEm, LocalDateTime criadaEm,
                           boolean vendaCancelada, int revisao) {
    public enum Situacao { PROGRAMADA, EM_ROTA, ENTREGUE, FALHA, CANCELADA }
    public enum Acao { CADASTRO, EDICAO, DESPACHO, RECEBIMENTO, TENTATIVA, REPROGRAMACAO, CANCELAMENTO }
    public record Entrada(Integer pedidoId, String destinatario, String endereco, LocalDate previsao,
                          String observacoes, Integer revisao) {}
    public record Despacho(Integer saidaId, Integer revisao) {}
    public record Registro(String detalhe, Integer revisao) {}
    public record Venda(int id, String destinatario, String endereco, LocalDate previsao) {}
    public record Viagem(int id, String placa, String motorista, String destino) {}
    public record Evento(int id, Situacao situacao, Acao acao, Integer saidaId, String placa, String motorista,
                         LocalDate previsao, String detalhe, String usuario, LocalDateTime registradaEm) {}
    public record Item(EntregaFrota entrega, boolean atrasada) {}
    public record Resumo(long programadas, long emRota, long entregues, long falhas, long canceladas, long atrasadas) {}
    public record Painel(List<Item> registros, Resumo resumo) {}
}
