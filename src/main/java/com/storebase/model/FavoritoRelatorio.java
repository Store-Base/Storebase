package com.storebase.model;

import java.util.Map;

/**
 * Os filtros de um relatorio guardados com um nome, de uma pessoa so.
 *
 * @param tela    caminho do relatorio no front, como /relatorios/vendas
 * @param filtros o que a tela precisa para se remontar
 */
public record FavoritoRelatorio(int id, String tela, String nome, Map<String, Object> filtros) {
}
