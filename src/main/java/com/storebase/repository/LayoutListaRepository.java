package com.storebase.repository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.LinkedHashMap;
import java.util.Map;

/** A tabela e de todas as empresas (global.sql): o jeito de ver a lista e da pessoa. */
@Repository
public class LayoutListaRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    public Map<String, String> daPessoa(int usuario) {
        Map<String, String> listas = new LinkedHashMap<>();
        jdbcTemplate.query("SELECT lista, colunas FROM layout_lista WHERE usuario_id = ? ORDER BY lista",
                rs -> {
                    listas.put(rs.getString("lista"), rs.getString("colunas"));
                }, usuario);
        return listas;
    }

    public void gravar(int usuario, String lista, String colunas) {
        jdbcTemplate.update("INSERT INTO layout_lista (usuario_id, lista, colunas) VALUES (?, ?, ?) "
                + "ON CONFLICT (usuario_id, lista) DO UPDATE SET colunas = EXCLUDED.colunas", usuario, lista, colunas);
    }

    public void apagar(int usuario, String lista) {
        jdbcTemplate.update("DELETE FROM layout_lista WHERE usuario_id = ? AND lista = ?", usuario, lista);
    }
}
