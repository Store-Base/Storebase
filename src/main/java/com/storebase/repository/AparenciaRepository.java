package com.storebase.repository;

import com.storebase.model.Aparencia;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/** A tabela tem uma linha so em cada empresa. */
@Repository
public class AparenciaRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    public Optional<Aparencia> buscar() {
        return jdbcTemplate.query("SELECT cor, logo, tema FROM configuracao_aparencia WHERE id = 1",
                (rs, rowNum) -> new Aparencia(rs.getString("cor"), rs.getString("logo"), rs.getString("tema"))).stream().findFirst();
    }

    public void salvar(Aparencia aparencia) {
        jdbcTemplate.update("INSERT INTO configuracao_aparencia (id, cor, logo, tema) VALUES (1, ?, ?, ?) "
                        + "ON CONFLICT (id) DO UPDATE SET cor = excluded.cor, logo = excluded.logo, tema = excluded.tema",
                aparencia.cor(), aparencia.logo(), aparencia.tema());
    }
}
