package com.storebase.repository;

import com.storebase.model.Loja;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public class LojaRepository {

    private static final RowMapper<Loja> MAPPER = (rs, rowNum) -> new Loja(rs.getInt("id"), rs.getString("nome"),
            rs.getString("endereco"), rs.getBoolean("ativa"));

    @Autowired
    private JdbcTemplate jdbcTemplate;

    public List<Loja> listar() {
        return jdbcTemplate.query("SELECT * FROM loja ORDER BY id", MAPPER);
    }

    public Optional<Loja> buscar(int id) {
        return jdbcTemplate.query("SELECT * FROM loja WHERE id = ?", MAPPER, id).stream().findFirst();
    }

    public int inserir(String nome, String endereco) {
        return jdbcTemplate.queryForObject("INSERT INTO loja (nome, endereco) VALUES (?, ?) RETURNING id",
                Integer.class, nome, endereco);
    }

    public void atualizar(int id, String nome, String endereco, boolean ativa) {
        jdbcTemplate.update("UPDATE loja SET nome = ?, endereco = ?, ativa = ? WHERE id = ?", nome, endereco, ativa, id);
    }

    /** Uma loja com mercadoria ou com o caixa aberto nao pode ser desativada. */
    public boolean temEstoque(int id) {
        return Boolean.TRUE.equals(jdbcTemplate.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM estoque_loja WHERE loja_id = ? AND quantidade > 0)", Boolean.class, id));
    }

    public boolean temCaixaAberto(int id) {
        return Boolean.TRUE.equals(jdbcTemplate.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM caixa WHERE loja_id = ? AND fechado_em IS NULL)", Boolean.class, id));
    }
}
