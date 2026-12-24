package com.storebase.repository;

import com.storebase.model.Localizacao;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public class LocalizacaoRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    public Optional<Localizacao.Nomes> buscarNomes() {
        return jdbcTemplate.query("SELECT * FROM configuracao_localizacao WHERE id = 1",
                (rs, rowNum) -> new Localizacao.Nomes(rs.getString("nome_corredor"), rs.getString("nome_prateleira"),
                        rs.getString("nome_gaveta"))).stream().findFirst();
    }

    public void salvarNomes(Localizacao.Nomes nomes) {
        jdbcTemplate.update("INSERT INTO configuracao_localizacao (id, nome_corredor, nome_prateleira, nome_gaveta) "
                        + "VALUES (1, ?, ?, ?) ON CONFLICT (id) DO UPDATE SET nome_corredor = excluded.nome_corredor, "
                        + "nome_prateleira = excluded.nome_prateleira, nome_gaveta = excluded.nome_gaveta",
                nomes.corredor(), nomes.prateleira(), nomes.gaveta());
    }

    public void mudar(int produtoId, Localizacao local) {
        jdbcTemplate.update("UPDATE produto SET corredor = ?, prateleira = ?, gaveta = ? WHERE id = ?",
                local.corredor(), local.prateleira(), local.gaveta(), produtoId);
    }
}
