package com.storebase.repository;

import com.storebase.model.Indicacao;
import com.storebase.util.Dinheiro;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.util.List;
import java.util.Optional;

@Repository
public class IndicacaoRepository {

    private static final String SELECT = "SELECT i.*, a.nome AS indicador, b.nome AS indicado FROM indicacao i "
            + "JOIN cliente a ON a.id = i.indicador_id JOIN cliente b ON b.id = i.indicado_id ";

    private static final RowMapper<Indicacao> MAPPER = (rs, rowNum) -> {
        Timestamp creditada = rs.getTimestamp("creditada_em");
        return new Indicacao(rs.getInt("id"), rs.getInt("indicador_id"), rs.getString("indicador"),
                rs.getInt("indicado_id"), rs.getString("indicado"), rs.getTimestamp("criada_em").toLocalDateTime(),
                rs.getObject("pedido_id", Integer.class), rs.getBigDecimal("valor"),
                creditada == null ? null : creditada.toLocalDateTime(), rs.getBigDecimal("compra_minima"),
                Dinheiro.ler(rs, "nao_estornado"));
    };

    @Autowired
    private JdbcTemplate jdbcTemplate;

    public List<Indicacao> listar() {
        return jdbcTemplate.query(SELECT + "ORDER BY i.criada_em DESC, i.id DESC", MAPPER);
    }

    public Optional<Indicacao> buscar(int id) {
        return jdbcTemplate.query(SELECT + "WHERE i.id = ?", MAPPER, id).stream().findFirst();
    }

    /** Trava a linha ate o fim da transacao, para o credito nao sair duas vezes. */
    public Optional<Indicacao> travarDoIndicado(int clienteId) {
        return jdbcTemplate.query(SELECT + "WHERE i.indicado_id = ? FOR UPDATE OF i", MAPPER, clienteId)
                .stream().findFirst();
    }

    public Optional<Integer> clienteDaVenda(int vendaId) {
        return jdbcTemplate.queryForList("SELECT cliente_id FROM pedido WHERE id = ? AND cliente_id IS NOT NULL",
                Integer.class, vendaId).stream().findFirst();
    }

    public boolean jaComprou(int clienteId) {
        return Boolean.TRUE.equals(jdbcTemplate.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM pedido WHERE cliente_id = ? AND cancelada_em IS NULL)",
                Boolean.class, clienteId));
    }

    /** Nao cancelada, sem nada em aberto, e o que nao foi devolvido alcanca o minimo. */
    public boolean vendaPaga(int vendaId, BigDecimal minimo) {
        return Boolean.TRUE.equals(jdbcTemplate.queryForObject("SELECT EXISTS (SELECT 1 FROM pedido p "
                        + "WHERE p.id = ? AND p.cancelada_em IS NULL AND p.valor_total - p.valor_devolvido > 0 "
                        + "AND p.valor_total - p.valor_devolvido >= ? AND NOT EXISTS (SELECT 1 FROM conta_receber r "
                        + "WHERE r.pedido_id = p.id AND r.cancelada_em IS NULL AND r.valor_pago < r.valor))",
                Boolean.class, vendaId, minimo));
    }

    public int inserir(int indicadorId, int indicadoId, int funcionarioId) {
        return jdbcTemplate.queryForObject("INSERT INTO indicacao (indicador_id, indicado_id, usuario_id) "
                + "VALUES (?, ?, ?) RETURNING id", Integer.class, indicadorId, indicadoId, funcionarioId);
    }

    public void excluir(int id) {
        jdbcTemplate.update("DELETE FROM indicacao WHERE id = ? AND creditada_em IS NULL", id);
    }

    public void marcarCreditada(int id, int vendaId, BigDecimal valor, BigDecimal compraMinima) {
        jdbcTemplate.update("UPDATE indicacao SET pedido_id = ?, valor = ?, compra_minima = ?, "
                + "creditada_em = clock_timestamp(), nao_estornado = 0 WHERE id = ?", vendaId, valor, compraMinima, id);
    }

    public void desmarcar(int id, BigDecimal naoEstornado) {
        jdbcTemplate.update("UPDATE indicacao SET pedido_id = NULL, valor = NULL, compra_minima = NULL, "
                + "creditada_em = NULL, nao_estornado = ? WHERE id = ?", naoEstornado, id);
    }
}
