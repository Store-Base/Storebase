package com.storebase.repository;

import com.storebase.model.Conversao;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;

@Repository
public class ConversaoRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    public List<Conversao> listar(int produtoId) {
        return jdbcTemplate.query("SELECT c.*, f.nome AS fornecedor FROM conversao_unidade c "
                + "LEFT JOIN fornecedor f ON f.id = c.fornecedor_id WHERE c.produto_id = ? "
                + "ORDER BY c.unidade, f.nome NULLS FIRST", (rs, n) -> new Conversao(rs.getString("unidade"),
                rs.getBigDecimal("fator"), rs.getObject("fornecedor_id", Integer.class),
                rs.getString("fornecedor")), produtoId);
    }

    public void apagar(int produtoId) {
        jdbcTemplate.update("DELETE FROM conversao_unidade WHERE produto_id = ?", produtoId);
    }

    public void gravar(int produtoId, Integer fornecedorId, String unidade, BigDecimal fator) {
        jdbcTemplate.update("INSERT INTO conversao_unidade (produto_id, fornecedor_id, unidade, fator) "
                + "VALUES (?, ?, ?, ?) ON CONFLICT (produto_id, unidade, (COALESCE(fornecedor_id, 0))) "
                + "DO UPDATE SET fator = EXCLUDED.fator", produtoId, fornecedorId, unidade, fator);
    }
}
