package com.storebase.repository;

import com.storebase.model.DadosPublicos.Guardado;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/** A tabela e do banco todo (global.sql): o dado publico e o mesmo para todas as empresas. */
@Repository
public class DadoPublicoRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    public Optional<Guardado> buscar(String chave) {
        return jdbcTemplate.query("SELECT conteudo, consultado_em FROM dado_publico WHERE chave = ?",
                (rs, rowNum) -> new Guardado(rs.getString("conteudo"),
                        rs.getTimestamp("consultado_em").toLocalDateTime()), chave).stream().findFirst();
    }

    public void salvar(String chave, String conteudo) {
        jdbcTemplate.update("INSERT INTO dado_publico (chave, conteudo, consultado_em) VALUES (?, ?, LOCALTIMESTAMP) "
                + "ON CONFLICT (chave) DO UPDATE SET conteudo = EXCLUDED.conteudo, "
                + "consultado_em = EXCLUDED.consultado_em", chave, conteudo);
    }
}
