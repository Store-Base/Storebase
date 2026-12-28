package com.storebase.model;

import com.fasterxml.jackson.annotation.JsonIgnore;

import java.math.BigDecimal;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.LocalDateTime;
import java.util.List;

/** NFS-e emitida em simulacao, no formato de chave de 50 digitos do padrao nacional. Sem valor fiscal. */
public record NotaServico(int id, Integer ordemId, int clienteId, String cliente, String documento, int serie, int numero,
                          String chave, String descricao, String codigo, BigDecimal aliquotaIss, BigDecimal valor,
                          BigDecimal valorIss, List<String> avisos, @JsonIgnore String xml, LocalDateTime emitidaEm,
                          LocalDateTime canceladaEm, String motivoCancelamento, Integer contaReceberId,
                          Retencao.Retido retido) {

    /** O que o tomador paga: o valor da nota menos o que ele reteve. */
    @JsonProperty("liquido")
    public BigDecimal getLiquido() {
        return valor.subtract(retido.total());
    }

    public record Configuracao(boolean ativa, Integer serie, Integer proximoNumero, String inscricaoMunicipal,
                               String codigoPadrao, BigDecimal aliquotaPadrao) {
    }

    /** Uma ordem entregue, com servico, que ainda nao tem NFS-e. */
    public record Pendente(int ordemId, String cliente, String equipamento, BigDecimal valor,
                           LocalDateTime entregueEm) {
    }
}
