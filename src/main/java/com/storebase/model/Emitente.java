package com.storebase.model;

/**
 * Dados fiscais da loja.
 *
 * @param crt          codigo de regime tributario, campo CRT da NF-e: 1 a 4
 * @param regimeIbsCbs REGULAR ou SIMPLES (IBS e CBS recolhidos dentro do Simples Nacional)
 *                     sempre REGULAR no CRT 3 e SIMPLES no MEI
 * @param regimeTributario nulo no cadastro antigo com CRT 3, que nao diz qual dos lucros e
 */
public record Emitente(String razaoSocial, String cnpj, String uf, String codigoIbge,
                       Integer crt, String regimeIbsCbs, RegimeTributario regimeTributario) {
}
