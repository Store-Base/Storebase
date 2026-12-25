package com.storebase.repository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class AcessoDadoRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    /** Abrir de novo a mesma coisa em 5 minutos nao repete a linha. */
    public void registrar(int usuarioId, int clienteId, String nome, String tela) {
        jdbcTemplate.update("INSERT INTO acesso_dado (usuario_id, cliente_id, nome, tela) "
                + "SELECT ?, ?, ?, ? WHERE NOT EXISTS (SELECT 1 FROM acesso_dado WHERE usuario_id = ? "
                + "AND cliente_id = ? AND tela = ? AND quando > clock_timestamp() - INTERVAL '5 minutes')",
                usuarioId, clienteId, nome, tela, usuarioId, clienteId, tela);
    }
}
