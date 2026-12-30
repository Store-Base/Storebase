package com.storebase.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Check-in declarado, nunca uma leitura de GPS em segundo plano. */
public final class RastreamentoEntrega {
    private RastreamentoEntrega() {}

    public enum Etapa { EM_TRANSITO, PROXIMO_DESTINO, NO_DESTINO, OCORRENCIA }
    public enum Fonte { MANUAL, DISPOSITIVO }
    public record Entrada(Etapa etapa, String uf, String cidade, BigDecimal latitude, BigDecimal longitude,
                          Fonte fonte, String observacoes, Integer revisaoEntrega) {}
    public record Cancelamento(String motivo) {}
    public record Posicao(int id, int entregaId, int despachoId, Integer saidaId, Etapa etapa, String uf, String cidade,
                          BigDecimal latitude, BigDecimal longitude, Fonte fonte, String observacoes,
                          LocalDateTime registradaEm, String usuario, LocalDateTime canceladaEm, String motivoCancelamento) {}
    public record Item(EntregaFrota entrega, Posicao ultimaPosicao, LinkInfo link) {}
    public record Painel(List<Item> registros, Resumo resumo) {}
    public record Resumo(long emRota, long semPosicaoEmRota, long ocorrenciasEmRota, long linksAtivos) {}
    public record LinkInfo(LocalDateTime expiraEm, boolean ativo) {}
    public record GerarLink(Integer dias) {}
    public record LinkCriado(String token, LocalDateTime expiraEm) {}
    public record ChavePublica(int empresaId, int entregaId) {}
    public record Consulta(String token) {}
    public record MarcoPublico(String tipo, LocalDateTime registradaEm) {}
    /** Lista estritamente permitida de dados públicos. Sem identificadores internos ou campos livres. */
    public record Publico(String situacao, LocalDate previsao, List<MarcoPublico> historico) {}
}
