package com.storebase.repository;

import com.storebase.model.PerfilAcesso;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.Arrays;
import java.util.List;

@Repository
public class PerfilAcessoRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    public List<PerfilAcesso> listar() {
        return jdbcTemplate.query("SELECT * FROM perfil_acesso ORDER BY LOWER(nome)", (rs, rowNum) ->
                new PerfilAcesso(rs.getInt("id"), rs.getString("nome"),
                        Arrays.stream(rs.getString("telas").split(",")).filter(t -> !t.isEmpty()).toList()));
    }

    public int inserir(String nome, List<String> telas) {
        return jdbcTemplate.queryForObject("INSERT INTO perfil_acesso (nome, telas) VALUES (?, ?) "
                + "ON CONFLICT (LOWER(nome)) DO UPDATE SET nome = EXCLUDED.nome, telas = EXCLUDED.telas RETURNING id",
                Integer.class, nome, String.join(",", telas));
    }

    public void excluir(int id) {
        jdbcTemplate.update("DELETE FROM perfil_acesso WHERE id = ?", id);
    }
}
