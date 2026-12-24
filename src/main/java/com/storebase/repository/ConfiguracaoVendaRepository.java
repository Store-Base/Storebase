package com.storebase.repository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** A tabela tem no maximo uma linha, com id 1. */
@Repository
public class ConfiguracaoVendaRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    /** Sem a linha, ninguem escolheu ainda: vale o desconto no total. */
    public boolean descontoPorItem() {
        return jdbcTemplate.queryForList(
                "SELECT desconto_por_item FROM configuracao_venda WHERE id = 1", Boolean.class)
                .stream().findFirst().orElse(false);
    }

    /** Desligado ate alguem ligar em Configuracoes. */
    public boolean regimeCaixa() {
        return jdbcTemplate.queryForList("SELECT regime_caixa FROM configuracao_venda WHERE id = 1", Boolean.class)
                .stream().findFirst().orElse(false);
    }

    public void salvar(boolean descontoPorItem, boolean regimeCaixa) {
        jdbcTemplate.update("INSERT INTO configuracao_venda (id, desconto_por_item, regime_caixa) VALUES (1, ?, ?) "
                + "ON CONFLICT (id) DO UPDATE SET desconto_por_item = EXCLUDED.desconto_por_item, "
                + "regime_caixa = EXCLUDED.regime_caixa", descontoPorItem, regimeCaixa);
    }

    /** Desligada ate alguem ligar em Configuracoes. */
    public boolean transferenciaEmpresas() {
        return jdbcTemplate.queryForList("SELECT transferencia_empresas FROM configuracao_venda WHERE id = 1",
                Boolean.class).stream().findFirst().orElse(false);
    }

    /** Chamar depois de {@link #salvar}: a linha precisa existir. */
    public void salvarTransferenciaEmpresas(boolean ligada) {
        jdbcTemplate.update("UPDATE configuracao_venda SET transferencia_empresas = ? WHERE id = 1", ligada);
    }
}
