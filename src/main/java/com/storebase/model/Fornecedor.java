package com.storebase.model;

/**
 * @param documento CPF ou CNPJ sem mascara, ou nulo
 * @param contato   nome de quem atende a loja
 */
public record Fornecedor(Integer id, String nome, String documento, String telefone, String email, String contato,
                         String observacao, Boolean ativo) {
}
