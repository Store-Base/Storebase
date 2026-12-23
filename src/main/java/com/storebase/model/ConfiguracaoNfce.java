package com.storebase.model;

/**
 * NFC-e simulada: liga ou desliga, numeracao e os dados da loja que o cadastro fiscal nao tem.
 *
 * @param proximoNumero numero da proxima NFC-e da serie
 */
public record ConfiguracaoNfce(boolean ativa, Integer serie, Integer proximoNumero, String inscricaoEstadual,
                               String logradouro, String numero, String bairro, String municipio, String cep) {
}
