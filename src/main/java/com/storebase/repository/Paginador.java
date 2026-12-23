package com.storebase.repository;

import com.storebase.model.Pagina;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

import java.util.ArrayList;
import java.util.List;

/** Consulta com COUNT, LIMIT e OFFSET. */
final class Paginador {

    static final int TAMANHO_MAXIMO = 100;

    private Paginador() {}

    /** Uma pagina depois do fim devolve a ultima, para a tela nao ficar vazia ao excluir o ultimo item. */
    static <T> Pagina<T> consultar(JdbcTemplate jdbc, RowMapper<T> mapper, String tabela, String filtro,
                                   List<Object> parametros, int page, int size) {
        // O id desempata nomes iguais; sem ele um registro pode repetir em duas paginas.
        return consultar(jdbc, mapper, tabela, filtro, "nome, id", parametros, page, size);
    }

    static <T> Pagina<T> consultar(JdbcTemplate jdbc, RowMapper<T> mapper, String tabela, String filtro,
                                   String ordem, List<Object> parametros, int page, int size) {
        if (page < 0) {
            throw new IllegalArgumentException("A página não pode ser negativa.");
        }
        if (size < 1 || size > TAMANHO_MAXIMO) {
            throw new IllegalArgumentException("O tamanho da página deve ficar entre 1 e " + TAMANHO_MAXIMO + ".");
        }
        String origem = " FROM " + tabela + " WHERE " + filtro;
        Long total = jdbc.queryForObject("SELECT COUNT(*)" + origem, Long.class, parametros.toArray());
        long totalElementos = total == null ? 0 : total;
        int totalPaginas = (int) ((totalElementos + size - 1) / size);
        int atual = Math.min(page, Math.max(0, totalPaginas - 1));

        List<Object> comLimite = new ArrayList<>(parametros);
        comLimite.add(size);
        comLimite.add((long) atual * size);
        List<T> linhas = jdbc.query("SELECT *" + origem + " ORDER BY " + ordem + " LIMIT ? OFFSET ?",
                mapper, comLimite.toArray());
        return new Pagina<>(linhas, totalElementos, totalPaginas, atual, size);
    }
}
