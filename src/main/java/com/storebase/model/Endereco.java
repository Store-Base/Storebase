package com.storebase.model;

/** Endereco extra do cliente, com um nome para escolher no pedido ("Obra", "Casa da praia"). */
public record Endereco(Integer id, String nome, String cep, String logradouro, String numero, String complemento,
                       String bairro, String cidade, String uf, String codigoIbge) {
}
