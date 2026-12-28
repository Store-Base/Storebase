package com.storebase.repository;

import com.storebase.model.AprovacaoConta;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/** A regra das contas a pagar que precisam de aprovacao e o limite de cada pessoa. */
@Repository
public class AprovacaoContaRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    public AprovacaoConta.Regra regra() {
        return jdbcTemplate.query("SELECT * FROM regra_aprovacao_conta WHERE id = 1", (rs, rowNum) ->
                        new AprovacaoConta.Regra(rs.getBigDecimal("limite"), rs.getBoolean("propria_proibida")))
                .stream().findFirst().orElse(AprovacaoConta.Regra.PADRAO);
    }

    public void salvarRegra(AprovacaoConta.Regra regra) {
        jdbcTemplate.update("INSERT INTO regra_aprovacao_conta (id, limite, propria_proibida) VALUES (1, ?, ?) "
                        + "ON CONFLICT (id) DO UPDATE SET limite = EXCLUDED.limite, "
                        + "propria_proibida = EXCLUDED.propria_proibida", regra.limite(), regra.propriaProibida());
    }

    public List<AprovacaoConta.Limite> limites() {
        return jdbcTemplate.query("SELECT l.*, u.nome FROM limite_aprovacao_conta l JOIN usuario u "
                + "ON u.id = l.usuario_id ORDER BY u.nome", (rs, rowNum) -> new AprovacaoConta.Limite(
                rs.getInt("usuario_id"), rs.getString("nome"), rs.getBigDecimal("limite")));
    }

    public Optional<BigDecimal> limiteDe(int usuarioId) {
        return jdbcTemplate.queryForList("SELECT limite FROM limite_aprovacao_conta WHERE usuario_id = ?",
                BigDecimal.class, usuarioId).stream().findFirst();
    }

    /** Limite nulo tira o da pessoa: volta a valer o geral. */
    public void salvarLimite(int usuarioId, BigDecimal limite) {
        if (limite == null) {
            jdbcTemplate.update("DELETE FROM limite_aprovacao_conta WHERE usuario_id = ?", usuarioId);
            return;
        }
        jdbcTemplate.update("INSERT INTO limite_aprovacao_conta (usuario_id, limite) VALUES (?, ?) "
                + "ON CONFLICT (usuario_id) DO UPDATE SET limite = EXCLUDED.limite", usuarioId, limite);
    }
}
