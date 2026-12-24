package com.storebase.model;

import java.math.BigDecimal;

/**
 * Transporte informado na NF-e.
 *
 * @param modalidade modFrete: 0 por conta do emitente, 1 do destinatario, 2 de terceiros, 3 proprio do remetente,
 *                   4 proprio do destinatario, 9 sem transporte
 */
public record Transporte(int modalidade, String transportadora, String documento, String inscricaoEstadual,
                         String endereco, String municipio, String uf, String placa, String ufPlaca,
                         Integer volumes, String especie, BigDecimal pesoLiquido, BigDecimal pesoBruto) {

    public static final Transporte SEM_TRANSPORTE = new Transporte(9, null, null, null, null, null, null, null, null,
            null, null, null, null);
}
