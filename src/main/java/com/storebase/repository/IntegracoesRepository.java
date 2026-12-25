package com.storebase.repository;

import com.storebase.model.Integracoes.Chaves;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** A tabela e do banco todo (global.sql). Sem linha gravada, vale tudo ligado. */
@Repository
public class IntegracoesRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    public Chaves chaves() {
        return jdbcTemplate.query("SELECT * FROM configuracao_integracoes WHERE id = 1", (rs, rowNum) -> new Chaves(
                rs.getBoolean("cep"), rs.getBoolean("cnpj"), rs.getBoolean("mapas"), rs.getBoolean("contatos"),
                rs.getBoolean("feriados"))).stream().findFirst().orElse(Chaves.PADRAO);
    }

    public void salvar(Chaves c) {
        jdbcTemplate.update("INSERT INTO configuracao_integracoes VALUES (1, ?, ?, ?, ?, ?) ON CONFLICT (id) "
                + "DO UPDATE SET cep = EXCLUDED.cep, cnpj = EXCLUDED.cnpj, mapas = EXCLUDED.mapas, "
                + "contatos = EXCLUDED.contatos, feriados = EXCLUDED.feriados",
                c.cep(), c.cnpj(), c.mapas(), c.contatos(), c.feriados());
    }
}
