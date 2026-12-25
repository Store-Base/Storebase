package com.storebase.repository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.Optional;

@Repository
public class ConfiguracaoEntradaRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    public Optional<BigDecimal> alertaDeCusto() {
        return jdbcTemplate.queryForList("SELECT alerta_custo FROM configuracao_entrada", BigDecimal.class)
                .stream().findFirst();
    }

    public void salvar(BigDecimal percentual) {
        jdbcTemplate.update("INSERT INTO configuracao_entrada (id, alerta_custo) VALUES (1, ?) "
                + "ON CONFLICT (id) DO UPDATE SET alerta_custo = EXCLUDED.alerta_custo", percentual);
    }
}
