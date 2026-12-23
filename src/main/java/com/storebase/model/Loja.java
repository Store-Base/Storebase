package com.storebase.model;

/** Loja de uma empresa, com o estoque separado. A de id 1 e a principal. */
public record Loja(int id, String nome, String endereco, boolean ativa) {
}
