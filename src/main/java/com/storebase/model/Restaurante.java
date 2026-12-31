package com.storebase.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public final class Restaurante {
    private Restaurante() {}
    public enum Tipo { MESA, BALCAO, RETIRADA }
    public enum Setor { COZINHA, BAR, BALCAO }
    public enum Situacao { ABERTA, FECHADA, CANCELADA }
    public enum Preparo { PENDENTE, PREPARANDO, PRONTO, ENTREGUE, CANCELADO;
        public boolean avancar(Preparo destino) {
            return switch (this) {
                case PENDENTE -> destino == PREPARANDO;
                case PREPARANDO -> destino == PRONTO;
                case PRONTO -> destino == ENTREGUE;
                default -> false;
            };
        }
    }
    public record Mesa(int id,String nome,int lugares,boolean ativo,int revisao,Integer comandaId) {}
    public record EntradaMesa(String nome,int lugares,boolean ativo,int revisao) {}
    public record Cardapio(int produtoId,String nome,String codigo,String categoria,Setor setor,boolean ativo,
                           boolean produtoAtivo,BigDecimal preco,BigDecimal estoque) {}
    public record EntradaCardapio(String categoria,Setor setor,boolean ativo) {}
    public record ProdutoDisponivel(int id,String nome,String codigo,BigDecimal preco,BigDecimal estoque) {}
    public record Comanda(int id,Tipo tipo,Integer mesaId,String local,String identificacao,Situacao status,
                          LocalDateTime abertaEm,LocalDateTime encerradaEm,Integer vendaId,BigDecimal totalVenda,
                          int revisao,BigDecimal subtotal,String motivo,boolean vendaCancelada) {}
    public record Item(int id,int comandaId,int produtoId,String nome,Setor setor,int quantidade,BigDecimal preco,
                       String observacao,Preparo status,LocalDateTime pedidoEm,LocalDateTime atualizadoEm,String motivo) {}
    // A cozinha não recebe preços, dados do cliente nem informações financeiras.
    public record Fila(int id,int comandaId,String local,String nome,Setor setor,int quantidade,String observacao,
                       Preparo status,LocalDateTime pedidoEm) {}
    public record Detalhe(Comanda comanda,List<Item> itens) {}
    public record Abertura(Tipo tipo,Integer mesaId,String identificacao) {}
    public record EntradaItem(int produtoId,int quantidade,String observacao,int revisao) {}
    public record Mudanca(Preparo anterior,Preparo destino,String motivo) {}
    public record Cancelamento(int revisao,String motivo) {}
    public record Conferencia(int revisao,BigDecimal subtotal,BigDecimal impostos,BigDecimal total) {}
    public record Fechamento(int revisao,String formaPagamento,BigDecimal impostos,BigDecimal valorRecebido) {}
}
