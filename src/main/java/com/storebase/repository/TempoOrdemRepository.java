package com.storebase.repository;

import com.storebase.model.TempoOrdem.Apontamento;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.util.List;
import java.util.Optional;

@Repository
public class TempoOrdemRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private static final String SELECT = "SELECT a.*, u.nome, ROUND(EXTRACT(EPOCH FROM "
            + "(COALESCE(a.fim, clock_timestamp()::timestamp) - a.inicio)) / 60) AS minutos "
            + "FROM apontamento_ordem a JOIN usuario u ON u.id = a.usuario_id ";

    private static final RowMapper<Apontamento> MAPPER = (rs, n) -> {
        Timestamp fim = rs.getTimestamp("fim");
        return new Apontamento(rs.getInt("id"), rs.getInt("usuario_id"), rs.getString("nome"),
                rs.getTimestamp("inicio").toLocalDateTime(), fim == null ? null : fim.toLocalDateTime(),
                rs.getString("motivo"), rs.getBoolean("concluiu"), rs.getInt("minutos"));
    };

    public List<Apontamento> daOrdem(int ordemId) {
        return jdbcTemplate.query(SELECT + "WHERE a.ordem_id = ? ORDER BY a.id", MAPPER, ordemId);
    }

    /** A ordem em que a pessoa esta com o relogio correndo. */
    public Optional<Integer> ordemAberta(int usuarioId) {
        return jdbcTemplate.queryForList("SELECT ordem_id FROM apontamento_ordem WHERE usuario_id = ? "
                + "AND fim IS NULL", Integer.class, usuarioId).stream().findFirst();
    }

    public void iniciar(int ordemId, int usuarioId) {
        jdbcTemplate.update("INSERT INTO apontamento_ordem (ordem_id, usuario_id) VALUES (?, ?)", ordemId, usuarioId);
    }

    public int parar(int ordemId, int usuarioId, String motivo, boolean concluiu) {
        return jdbcTemplate.update("UPDATE apontamento_ordem SET fim = clock_timestamp(), motivo = ?, concluiu = ? "
                + "WHERE ordem_id = ? AND usuario_id = ? AND fim IS NULL", motivo, concluiu, ordemId, usuarioId);
    }

    /** A ordem encerrada para o relogio de todos. */
    public void pararTodos(int ordemId) {
        jdbcTemplate.update("UPDATE apontamento_ordem SET fim = clock_timestamp() WHERE ordem_id = ? "
                + "AND fim IS NULL", ordemId);
    }

    public void excluir(int id) {
        jdbcTemplate.update("DELETE FROM apontamento_ordem WHERE id = ?", id);
    }

    /** Os minutos que a tabela de servicos preve para os servicos da ordem. */
    public int previsto(int ordemId) {
        return jdbcTemplate.queryForObject("SELECT COALESCE(SUM(s.minutos * o.quantidade), 0) FROM servico_ordem o "
                + "JOIN servico s ON s.id = o.servico_id WHERE o.ordem_id = ?", Integer.class, ordemId);
    }
}
