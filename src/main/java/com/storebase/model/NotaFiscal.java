package com.storebase.model;

import com.fasterxml.jackson.annotation.JsonIgnore;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * NF-e (modelo 55) emitida em homologacao simulada.
 *
 * @param tipo VENDA, DEVOLUCAO_CLIENTE ou DEVOLUCAO_FORNECEDOR
 */
public record NotaFiscal(int id, String tipo, Integer vendaId, Integer devolucaoId, Integer devolucaoFornecedorId,
                         int serie, int numero, String chave, String protocolo, String parceiro, BigDecimal valor,
                         LocalDateTime emitidaEm, LocalDateTime canceladaEm, List<String> avisos,
                         @JsonIgnore String xml, List<Evento> eventos) {

    public NotaFiscal comEventos(List<Evento> lista) {
        return new NotaFiscal(id, tipo, vendaId, devolucaoId, devolucaoFornecedorId, serie, numero, chave, protocolo,
                parceiro, valor, emitidaEm, canceladaEm, avisos, xml, lista);
    }

    /** @param tipo CANCELAMENTO ou CORRECAO */
    public record Evento(int id, String tipo, int sequencia, String texto, String protocolo, LocalDateTime data) {
    }

    /**
     * @param ativa  liga a emissao de NF-e
     * @param prazos aplica os prazos legais de cancelamento (24 horas; NFC-e, 30 minutos) e de correcao (30 dias)
     */
    public record Configuracao(boolean ativa, Integer serie, Integer proximoNumero, boolean prazos, Boolean difal) {
    }

    /**
     * @param clienteId destinatario, so na venda avulsa
     * @param retirada  o consumidor de outro estado comprou e levou na loja: a operacao e interna, sem DIFAL
     */
    public record Emissao(Integer clienteId, Transporte transporte, boolean retirada) {
    }

    /**
     * @param erro    impede a emissao
     * @param caminho tela do sistema onde se corrige, ou nulo
     */
    public record Pendencia(boolean erro, String mensagem, String caminho) {
    }

    /** Uma linha da central de notas. @param origem NFCE, NFE ou RECEBIDA */
    public record Resumo(String origem, int id, String tipo, int modelo, String numero, String serie, String chave,
                         String parceiro, BigDecimal valor, LocalDateTime data, boolean cancelada, boolean temXml,
                         Integer vendaId, int correcoes) {
    }

    public record Inutilizacao(int id, int modelo, int serie, int numeroInicial, int numeroFinal,
                               String justificativa, String protocolo, LocalDateTime data) {
    }

    /** @param faltando numeros abaixo do ultimo que nao viraram nota nem foram inutilizados, em faixas */
    public record Serie(int modelo, int serie, int ultimoNumero, List<Faixa> faltando) {
    }

    /** Uma venda que ainda pode virar nota, para importar na tela de NF-e ou de NFC-e. */
    public record VendaSemNota(int id, LocalDateTime data, Integer clienteId, String cliente, BigDecimal valor) {
    }

    public record Faixa(int inicio, int fim) {
    }
}
