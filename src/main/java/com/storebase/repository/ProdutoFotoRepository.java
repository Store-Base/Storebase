package com.storebase.repository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public class ProdutoFotoRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    public Optional<String> buscar(int produtoId) {
        return jdbcTemplate.queryForList("SELECT imagem FROM produto_foto WHERE produto_id = ?", String.class,
                produtoId).stream().findFirst();
    }

    public void salvar(int produtoId, String imagem) {
        jdbcTemplate.update("INSERT INTO produto_foto (produto_id, imagem) VALUES (?, ?) "
                + "ON CONFLICT (produto_id) DO UPDATE SET imagem = EXCLUDED.imagem", produtoId, imagem);
    }

    public void excluir(int produtoId) {
        jdbcTemplate.update("DELETE FROM produto_foto WHERE produto_id = ?", produtoId);
    }
}
