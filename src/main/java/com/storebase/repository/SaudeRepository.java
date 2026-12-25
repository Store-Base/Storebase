package com.storebase.repository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public class SaudeRepository {

    /** As integracoes ligadas e onde cada uma grava a ultima falha. */
    public enum Integracao {
        TELEGRAM("SELECT ultimo_erro FROM configuracao_telegram"),
        PLANILHAS("SELECT ultimo_erro FROM planilha_google WHERE token IS NOT NULL"),
        NOTION("SELECT erro FROM integracao_notion WHERE ligado"),
        AVISO_DE_ESTOQUE("SELECT ultimo_erro FROM configuracao_aviso WHERE aviso_ligado");

        private final String sql;

        Integracao(String sql) {
            this.sql = sql;
        }
    }

    @Autowired
    private JdbcTemplate jdbcTemplate;

    public String tamanhoDoBanco() {
        return jdbcTemplate.queryForObject("SELECT pg_size_pretty(pg_database_size(current_database()))",
                String.class);
    }

    /** Vazia se desligada; um texto vazio se nao ha falha gravada. */
    public List<String> ultimaFalha(Integracao integracao) {
        return jdbcTemplate.query(integracao.sql,
                (rs, n) -> rs.getString(1) == null ? "" : rs.getString(1));
    }
}
