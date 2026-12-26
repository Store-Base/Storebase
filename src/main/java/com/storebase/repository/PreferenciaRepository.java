package com.storebase.repository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/** A tabela e de todas as empresas (global.sql): o jeito de ver e da pessoa. */
@Repository
public class PreferenciaRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    public Optional<String> daPessoa(int usuario) {
        return jdbcTemplate.queryForList("SELECT conteudo FROM preferencia_usuario WHERE usuario_id = ?",
                String.class, usuario).stream().findFirst();
    }

    public void gravar(int usuario, String conteudo) {
        jdbcTemplate.update("INSERT INTO preferencia_usuario (usuario_id, conteudo) VALUES (?, ?) "
                + "ON CONFLICT (usuario_id) DO UPDATE SET conteudo = EXCLUDED.conteudo", usuario, conteudo);
    }
}
