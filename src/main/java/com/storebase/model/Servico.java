package com.storebase.model;

import java.math.BigDecimal;

/**
 * Um servico da tabela da loja.
 *
 * @param codigo      item da lista da LC 116/2003, como 14.01
 * @param aliquotaIss a do municipio para este servico; nula, vale a padrao da NFS-e
 */
public record Servico(int id, String nome, BigDecimal preco, Integer minutos, String codigo, BigDecimal aliquotaIss) {
}
