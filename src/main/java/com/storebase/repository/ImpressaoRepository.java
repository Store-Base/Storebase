package com.storebase.repository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;

/** O que ja saiu na impressao em lote. */
@Repository
public class ImpressaoRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    public List<Integer> impressos(String tipo) {
        return jdbcTemplate.queryForList("SELECT referencia_id FROM impressao WHERE tipo = ?", Integer.class, tipo);
    }

    public void marcar(String tipo, List<Integer> ids, int usuarioId) {
        jdbcTemplate.batchUpdate("INSERT INTO impressao (tipo, referencia_id, usuario_id) VALUES (?, ?, ?) "
                        + "ON CONFLICT (tipo, referencia_id) DO UPDATE SET impresso_em = CURRENT_TIMESTAMP, "
                        + "usuario_id = EXCLUDED.usuario_id",
                ids.stream().map(id -> new Object[]{tipo, id, usuarioId}).toList());
    }
}
