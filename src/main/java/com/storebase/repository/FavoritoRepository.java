package com.storebase.repository;

import com.storebase.model.FavoritoRelatorio;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.ObjectMapper;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Todo comando leva o id da pessoa: ninguem le nem muda o favorito de outra. */
@Repository
public class FavoritoRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    public List<FavoritoRelatorio> listar(int usuarioId) {
        return jdbcTemplate.query("SELECT * FROM favorito_relatorio WHERE usuario_id = ? ORDER BY LOWER(nome), id",
                (rs, rowNum) -> {
                    Map<String, Object> filtros = new LinkedHashMap<>();
                    objectMapper.readTree(rs.getString("filtros")).properties().forEach(campo -> filtros
                            .put(campo.getKey(), objectMapper.convertValue(campo.getValue(), Object.class)));
                    return new FavoritoRelatorio(rs.getInt("id"), rs.getString("tela"), rs.getString("nome"), filtros);
                }, usuarioId);
    }

    public int inserir(int usuarioId, String tela, String nome, String filtros) {
        return jdbcTemplate.queryForObject("INSERT INTO favorito_relatorio (usuario_id, tela, nome, filtros) "
                + "VALUES (?, ?, ?, ?) RETURNING id", Integer.class, usuarioId, tela, nome, filtros);
    }

    public boolean atualizar(int usuarioId, int id, String nome, String filtros) {
        return jdbcTemplate.update("UPDATE favorito_relatorio SET nome = ?, filtros = ? WHERE id = ? "
                + "AND usuario_id = ?", nome, filtros, id, usuarioId) > 0;
    }

    public void excluir(int usuarioId, int id) {
        jdbcTemplate.update("DELETE FROM favorito_relatorio WHERE id = ? AND usuario_id = ?", id, usuarioId);
    }
}
