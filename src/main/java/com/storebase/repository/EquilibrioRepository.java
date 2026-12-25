package com.storebase.repository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.HashMap;
import java.util.Map;

@Repository
public class EquilibrioRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    public int diasDeVenda() {
        return jdbcTemplate.queryForObject("SELECT dias_de_venda FROM configuracao_equilibrio WHERE id = 1",
                Integer.class);
    }

    public void salvarDias(int dias) {
        jdbcTemplate.update("UPDATE configuracao_equilibrio SET dias_de_venda = ? WHERE id = 1", dias);
    }

    /** So os tipos em que alguem escolheu o comportamento. */
    public Map<Integer, String> escolhas() {
        Map<Integer, String> escolhas = new HashMap<>();
        jdbcTemplate.query("SELECT id, comportamento FROM plano_conta WHERE comportamento IS NOT NULL",
                rs -> {
                    escolhas.put(rs.getInt("id"), rs.getString("comportamento"));
                });
        return escolhas;
    }

    /** O tipo das taxas de cartao fica fora da configuracao lida pelas telas. */
    public Integer tipoDaTaxaDeCartao() {
        return jdbcTemplate.queryForObject("SELECT taxa_cartao FROM configuracao_plano WHERE id = 1", Integer.class);
    }

    public void escolher(int tipoId, String comportamento) {
        jdbcTemplate.update("UPDATE plano_conta SET comportamento = ? WHERE id = ?", comportamento, tipoId);
    }
}
