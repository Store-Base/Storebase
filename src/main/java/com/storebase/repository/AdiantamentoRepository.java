package com.storebase.repository;

import com.storebase.model.Adiantamento;
import com.storebase.util.Dinheiro;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;

/**
 * O adiantamento do cliente e o proprio credito dele (movimento_credito); o do fornecedor, o credito que se tem com
 * ele (credito_fornecedor).
 */
@Repository
public class AdiantamentoRepository {

    private static final String TIPOS = "('ADIANTAMENTO', 'SALDO_DEVOLVIDO')";

    @Autowired
    private JdbcTemplate jdbcTemplate;

    public List<Adiantamento.Saldo> saldosDeClientes() {
        return saldos("SELECT c.id, c.nome, c.saldo_credito AS saldo, SUM(m.valor) AS adiantado FROM cliente c "
                + "JOIN movimento_credito m ON m.cliente_id = c.id AND m.tipo IN " + TIPOS
                + " GROUP BY c.id HAVING c.saldo_credito > 0 ORDER BY c.nome");
    }

    public List<Adiantamento.Saldo> saldosDeFornecedores() {
        return saldos("SELECT f.id, f.nome, SUM(c.valor) AS saldo, "
                + "COALESCE(SUM(c.valor) FILTER (WHERE c.tipo IN " + TIPOS + "), 0) AS adiantado "
                + "FROM fornecedor f JOIN credito_fornecedor c ON c.fornecedor_id = f.id GROUP BY f.id "
                + "HAVING SUM(c.valor) > 0 ORDER BY f.nome");
    }

    private List<Adiantamento.Saldo> saldos(String sql) {
        return jdbcTemplate.query(sql, (rs, n) -> {
            BigDecimal saldo = Dinheiro.ler(rs, "saldo");
            BigDecimal adiantado = Dinheiro.ler(rs, "adiantado");
            return new Adiantamento.Saldo(rs.getInt("id"), rs.getString("nome"), saldo,
                    saldo.min(adiantado).max(Dinheiro.ZERO));
        });
    }

    public BigDecimal adiantadoPeloCliente(int clienteId) {
        return Dinheiro.aceitar(jdbcTemplate.queryForObject("SELECT COALESCE(SUM(valor), 0) FROM movimento_credito "
                + "WHERE cliente_id = ? AND tipo IN " + TIPOS, BigDecimal.class, clienteId));
    }

    public BigDecimal adiantadoAoFornecedor(int fornecedorId) {
        return Dinheiro.aceitar(jdbcTemplate.queryForObject("SELECT COALESCE(SUM(valor), 0) FROM credito_fornecedor "
                + "WHERE fornecedor_id = ? AND tipo IN " + TIPOS, BigDecimal.class, fornecedorId));
    }

    public void formaDoUltimoDoCliente(int clienteId, String forma) {
        jdbcTemplate.update("UPDATE movimento_credito SET forma_pagamento = ? WHERE id = (SELECT MAX(id) "
                + "FROM movimento_credito WHERE cliente_id = ?)", forma, clienteId);
    }

    public void lancarNoFornecedor(int fornecedorId, BigDecimal valor, String tipo, String forma, int usuarioId) {
        jdbcTemplate.update("INSERT INTO credito_fornecedor (fornecedor_id, valor, tipo, forma_pagamento, usuario_id) "
                + "VALUES (?, ?, ?, ?, ?)", fornecedorId, valor, tipo, forma, usuarioId);
    }

    public List<Adiantamento.Lancamento> deClientes() {
        return lancamentos("SELECT m.data, c.id, c.nome, m.valor, m.forma_pagamento, u.nome AS funcionario "
                + "FROM movimento_credito m JOIN cliente c ON c.id = m.cliente_id JOIN usuario u ON u.id = m.usuario_id "
                + "WHERE m.tipo IN " + TIPOS + " ORDER BY m.id DESC LIMIT 200");
    }

    public List<Adiantamento.Lancamento> deFornecedores() {
        return lancamentos("SELECT m.data, f.id, f.nome, m.valor, m.forma_pagamento, u.nome AS funcionario "
                + "FROM credito_fornecedor m JOIN fornecedor f ON f.id = m.fornecedor_id "
                + "JOIN usuario u ON u.id = m.usuario_id WHERE m.tipo IN " + TIPOS + " ORDER BY m.id DESC LIMIT 200");
    }

    private List<Adiantamento.Lancamento> lancamentos(String sql) {
        return jdbcTemplate.query(sql, (rs, n) -> new Adiantamento.Lancamento(
                rs.getTimestamp("data").toLocalDateTime(), rs.getInt("id"), rs.getString("nome"),
                Dinheiro.ler(rs, "valor"), rs.getString("forma_pagamento"), rs.getString("funcionario")));
    }
}
