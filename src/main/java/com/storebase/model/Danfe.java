package com.storebase.model;

import java.math.BigDecimal;
import java.util.List;

/** O que o DANFE em folha A4 imprime, lido do proprio XML. Os codigos sao os da nota. */
public record Danfe(String chave, String numero, String serie, String natureza, String tipo, String emissao,
                    String protocolo, String autorizacao, Parte emitente, Parte destinatario, List<Item> itens,
                    BigDecimal baseIcms, BigDecimal valorIcms, BigDecimal baseSt, BigDecimal valorSt,
                    BigDecimal valorProdutos, BigDecimal frete, BigDecimal seguro, BigDecimal desconto,
                    BigDecimal outros, BigDecimal valorIpi, BigDecimal valorTotal, String modalidadeFrete,
                    String transportadora, String documentoTransportadora, String placa, String volumes,
                    String especie, String pesoLiquido, String pesoBruto, String referencia, String observacoes) {

    public record Parte(String nome, String documento, String inscricaoEstadual, String endereco, String municipio,
                        String uf, String cep) {
    }

    public record Item(String codigo, String descricao, String ncm, String cst, String cfop, String unidade,
                       BigDecimal quantidade, BigDecimal valorUnitario, BigDecimal valorTotal, BigDecimal baseIcms,
                       BigDecimal valorIcms, BigDecimal aliquotaIcms) {
    }
}
