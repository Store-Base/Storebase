package com.storebase.model;

import java.util.List;

/** Resposta paginada da API. A pagina comeca em zero. */
public record Pagina<T>(List<T> content, long totalElements, int totalPages, int currentPage, int size) {}
