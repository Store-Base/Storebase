package com.storebase.repository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.LinkedHashMap;
import java.util.Map;

@Repository
public class AtalhoRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    /** Acao e tecla, so das que foram trocadas. */
    public Map<String, String> listar() {
        Map<String, String> trocadas = new LinkedHashMap<>();
        jdbcTemplate.query("SELECT acao, tecla FROM atalho", rs -> {
            trocadas.put(rs.getString("acao"), rs.getString("tecla"));
        });
        return trocadas;
    }

    public void substituir(Map<String, String> trocadas) {
        jdbcTemplate.update("DELETE FROM atalho");
        trocadas.forEach((acao, tecla) ->
                jdbcTemplate.update("INSERT INTO atalho (acao, tecla) VALUES (?, ?)", acao, tecla));
    }
}
