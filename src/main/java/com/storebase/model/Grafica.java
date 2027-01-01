package com.storebase.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public final class Grafica {
    private Grafica(){}
    public enum Tipo { IMPRESSAO, ADESIVO, BRINDE, COMUNICACAO_VISUAL, OUTRO }
    public enum Cores { PB, COLORIDO, MISTO, NAO_APLICAVEL }
    public enum Faces { FRENTE, FRENTE_VERSO, NAO_APLICAVEL }
    public enum Estado { AGUARDANDO_ARTE, ARTE_EM_APROVACAO, ARTE_APROVADA, EM_PRODUCAO, PRONTA, ENTREGUE, CANCELADA }
    public enum EstadoArte { PENDENTE, APROVADA, REPROVADA, SUBSTITUIDA }
    public record Entrada(int orcamentoId,String titulo,Tipo tipo,String material,String formato,String acabamento,
                          Cores cores,Faces faces,int tiragem,LocalDateTime prazo,String observacao,int revisao){}
    public record Pedido(int id,int orcamentoId,String cliente,BigDecimal total,String statusOrcamento,Integer vendaId,
                         boolean vendaCancelada,String titulo,Tipo tipo,String material,String formato,String acabamento,
                         Cores cores,Faces faces,int tiragem,LocalDateTime prazo,String observacao,Estado status,
                         String conferencia,String motivo,LocalDateTime criadoEm,int revisao){}
    public record Arte(int id,int numero,String referencia,String observacao,EstadoArte status,
                       String assinaturaOrcamento,LocalDateTime criadaEm,LocalDateTime decididaEm,Integer decididaPor,
                       String aprovador,String motivo){}
    public record Detalhe(Pedido pedido,List<Arte> artes,boolean arteCompativel){}
    public record Opcao(int id,String cliente,BigDecimal total,LocalDate venceEm){}
    /** Projeção sem dados do orçamento, cliente, preços ou decisão comercial. */
    public record Fila(int id,String titulo,Tipo tipo,String material,String formato,String acabamento,Cores cores,
                       Faces faces,int tiragem,LocalDateTime prazo,String observacao,Estado status,
                       int numeroArte,String referencia,String conferencia,int revisao){}
    public record Prazo(LocalDateTime prazo,int revisao){}
    public record NovaArte(String referencia,String observacao,int revisao){}
    public record Decisao(EstadoArte decisao,String aprovador,String motivo,int revisao){}
    public record Producao(Estado destino,String conferencia,int revisao){}
    public record Acao(int revisao,String motivo){}
}
