package com.storebase.repository;

import com.storebase.util.Dinheiro;
import java.math.BigDecimal;
import com.storebase.model.MovimentoCredito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.util.List;

/** O saldo muda sempre no proprio UPDATE, para duas vendas ao mesmo tempo nao gastarem o mesmo credito. */
@Repository
public class CreditoRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    /** Devolve 0 quando o cliente foi excluido ou o saldo passaria do limite. */
    public int somar(int clienteId, BigDecimal valor, boolean conferirLimite) {
        return jdbcTemplate.update("UPDATE cliente SET saldo_credito = saldo_credito + ? "
                + "WHERE id = ? AND ativo = true AND (NOT ? OR limite_credito IS NULL "
                + "OR saldo_credito + ? <= limite_credito)", valor, clienteId, conferirLimite, valor);
    }

    /** Devolve 0 quando o saldo nao cobre o valor. */
    public int baixar(int clienteId, BigDecimal valor) {
        return jdbcTemplate.update("UPDATE cliente SET saldo_credito = saldo_credito - ? "
                + "WHERE id = ? AND ativo = true AND saldo_credito >= ?", valor, clienteId, valor);
    }

    public void definirLimite(int clienteId, BigDecimal limite) {
        jdbcTemplate.update("UPDATE cliente SET limite_credito = ? WHERE id = ?", limite, clienteId);
    }

    public void registrar(int clienteId, MovimentoCredito.Tipo tipo, BigDecimal valor, Integer vendaId,
                          Integer devolucaoId, int funcionarioId, String observacao) {
        jdbcTemplate.update("INSERT INTO movimento_credito (cliente_id, tipo, valor, pedido_id, devolucao_id, "
                + "usuario_id, observacao) VALUES (?, ?, ?, ?, ?, ?, ?)", clienteId, tipo.name(), valor, vendaId,
                devolucaoId, funcionarioId, observacao);
    }

    public List<MovimentoCredito> listar(int clienteId) {
        String sql = "SELECT m.*, u.nome AS funcionario FROM movimento_credito m "
                + "JOIN usuario u ON m.usuario_id = u.id WHERE m.cliente_id = ? ORDER BY m.id DESC";
        return jdbcTemplate.query(sql, (rs, rowNum) -> {
            Timestamp data = rs.getTimestamp("data");
            return new MovimentoCredito(rs.getInt("id"), data.toLocalDateTime(),
                    MovimentoCredito.Tipo.valueOf(rs.getString("tipo")), Dinheiro.ler(rs, "valor"),
                    rs.getObject("pedido_id", Integer.class), rs.getObject("devolucao_id", Integer.class),
                    rs.getString("funcionario"), rs.getString("observacao"));
        }, clienteId);
    }
}
