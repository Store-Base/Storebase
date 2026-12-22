package com.storebase.repository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.Optional;

/** A tabela tem no maximo uma linha, com id 1. */
@Repository
public class ConfiguracaoTributariaRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    /** Sem a linha, ninguem ligou ainda: vale desligada. */
    public boolean reformaAtiva() {
        return jdbcTemplate.queryForList(
                "SELECT reforma_ativa FROM configuracao_tributaria WHERE id = 1", Boolean.class)
                .stream().findFirst().orElse(false);
    }

    public Optional<LocalDate> inicioCobranca() {
        return jdbcTemplate.queryForList(
                "SELECT inicio_cobranca FROM configuracao_tributaria WHERE id = 1", LocalDate.class)
                .stream().findFirst();
    }

    public void salvar(boolean reformaAtiva, LocalDate inicioCobranca) {
        jdbcTemplate.update("INSERT INTO configuracao_tributaria (id, reforma_ativa, inicio_cobranca) VALUES (1, ?, ?) "
                + "ON CONFLICT (id) DO UPDATE SET reforma_ativa = EXCLUDED.reforma_ativa, "
                + "inicio_cobranca = EXCLUDED.inicio_cobranca", reformaAtiva, inicioCobranca);
    }
}
