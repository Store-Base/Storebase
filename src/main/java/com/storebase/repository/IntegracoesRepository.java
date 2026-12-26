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
                rs.getBoolean("feriados"), rs.getBoolean("isbn"), rs.getBoolean("ddd"), rs.getBoolean("mapa_brasil"),
                rs.getBoolean("expectativas"), rs.getBoolean("indices"))).stream().findFirst().orElse(Chaves.PADRAO);
    }

    public void salvar(Chaves c) {
        jdbcTemplate.update("INSERT INTO configuracao_integracoes (id, cep, cnpj, mapas, contatos, feriados, isbn, ddd, "
                + "mapa_brasil, expectativas, indices) VALUES (1, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?) ON CONFLICT (id) "
                + "DO UPDATE SET cep = EXCLUDED.cep, cnpj = EXCLUDED.cnpj, mapas = EXCLUDED.mapas, "
                + "contatos = EXCLUDED.contatos, feriados = EXCLUDED.feriados, isbn = EXCLUDED.isbn, ddd = EXCLUDED.ddd, "
                + "mapa_brasil = EXCLUDED.mapa_brasil, expectativas = EXCLUDED.expectativas, indices = EXCLUDED.indices",
                c.cep(), c.cnpj(), c.mapas(), c.contatos(), c.feriados(), c.isbn(), c.ddd(), c.mapaBrasil(),
                c.expectativas(), c.indices());
    }
}
