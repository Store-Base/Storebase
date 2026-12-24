package com.storebase.model;

/**
 * @param documento CPF ou CNPJ sem mascara, ou nulo
 * @param contato   nome de quem atende a loja
 */
public record Fornecedor(Integer id, String nome, String documento, String telefone, String email, String contato,
                         String observacao, Boolean ativo, String inscricaoEstadual, String cep, String logradouro,
                         String numero, String bairro, String cidade, String uf, String codigoIbge) {

    /** Sem endereco. */
    public Fornecedor(Integer id, String nome, String documento, String telefone, String email, String contato,
                      String observacao, Boolean ativo) {
        this(id, nome, documento, telefone, email, contato, observacao, ativo, null, null, null, null, null, null,
                null, null);
    }

    /** O mesmo cadastro com outro documento. */
    public Fornecedor comDocumento(String novo) {
        return new Fornecedor(id, nome, novo, telefone, email, contato, observacao, ativo, inscricaoEstadual, cep,
                logradouro, numero, bairro, cidade, uf, codigoIbge);
    }

    /** O mesmo cadastro com o endereco e a inscricao lidos de uma nota. */
    public Fornecedor comEndereco(Fornecedor lido) {
        return new Fornecedor(id, nome, documento, telefone, email, contato, observacao, ativo,
                lido.inscricaoEstadual, lido.cep, lido.logradouro, lido.numero, lido.bairro, lido.cidade, lido.uf,
                lido.codigoIbge);
    }
}
