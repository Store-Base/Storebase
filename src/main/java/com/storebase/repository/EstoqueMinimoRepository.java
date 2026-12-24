package com.storebase.repository;

import com.storebase.model.EstoqueMinimo.DaLoja;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class EstoqueMinimoRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    public DaLoja buscar(int produtoId, int lojaId, String loja) {
        return jdbcTemplate.queryForObject("SELECT " + EstoqueSql.naLoja("p", lojaId) + " AS quantidade, "
                + "(SELECT m.minimo FROM estoque_minimo_loja m WHERE m.produto_id = p.id AND m.loja_id = ?) AS minimo "
                + "FROM produto p WHERE p.id = ?",
                (rs, rowNum) -> new DaLoja(lojaId, loja, rs.getInt("quantidade"), rs.getObject("minimo", Integer.class)),
                lojaId, produtoId);
    }

    public void gravar(int produtoId, int lojaId, int minimo) {
        jdbcTemplate.update("INSERT INTO estoque_minimo_loja (produto_id, loja_id, minimo) VALUES (?, ?, ?) "
                + "ON CONFLICT (produto_id, loja_id) DO UPDATE SET minimo = EXCLUDED.minimo", produtoId, lojaId, minimo);
    }

    public void apagar(int produtoId, int lojaId) {
        jdbcTemplate.update("DELETE FROM estoque_minimo_loja WHERE produto_id = ? AND loja_id = ?", produtoId, lojaId);
    }
}
