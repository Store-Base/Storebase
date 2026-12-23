package com.storebase.model;

import com.fasterxml.jackson.annotation.JsonIgnore;

/**
 * Cada empresa tem os proprios produtos, clientes, estoque, vendas e configuracoes.
 *
 * @param esquema onde ficam as tabelas dela no banco; nulo na principal. Controle interno: nao sai pela API
 */
public record Empresa(int id, String nome, boolean ativa, @JsonIgnore String esquema) {
}
