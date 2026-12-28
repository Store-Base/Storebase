package com.storebase.model;

import com.fasterxml.jackson.annotation.JsonIgnore;

import java.util.List;

/**
 * Cada empresa tem os proprios produtos, clientes, estoque, vendas e configuracoes.
 *
 * @param esquema onde ficam as tabelas dela no banco; nulo na principal. Controle interno: nao sai pela API
 * @param ramo    o escolhido no cadastro; nulo nas empresas anteriores aos modulos
 * @param modulos os ligados nesta empresa
 */
public record Empresa(int id, String nome, boolean ativa, @JsonIgnore String esquema, Ramo ramo,
                      List<Modulo> modulos) {
}
