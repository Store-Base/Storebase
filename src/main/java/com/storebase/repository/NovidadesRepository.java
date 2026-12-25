package com.storebase.repository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/** Ate que versao cada funcionario ja viu o que mudou. */
@Repository
public class NovidadesRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    public Optional<String> versaoVista(int usuario) {
        return jdbcTemplate.query("SELECT versao_vista FROM usuario WHERE id = ? AND versao_vista IS NOT NULL",
                (rs, n) -> rs.getString(1), usuario).stream().findFirst();
    }

    public void marcar(int usuario, String versao) {
        jdbcTemplate.update("UPDATE usuario SET versao_vista = ? WHERE id = ?", versao, usuario);
    }
}
