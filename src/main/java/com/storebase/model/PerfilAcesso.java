package com.storebase.model;

import java.util.List;

/** Um conjunto de telas salvo para marcar no cadastro de um funcionario. */
public record PerfilAcesso(Integer id, String nome, List<String> telas) {
}
