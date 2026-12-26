package com.storebase.repository;

import com.storebase.util.Quantidade;
import java.math.BigDecimal;
import com.storebase.model.Retirada;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public class RetiradaRepository {

    /** O que saiu em retiradas que valem, por venda e produto. */
    private static final String LEVADO = "(SELECT r.pedido_id, ir.produto_id, SUM(ir.quantidade) AS quantidade "
            + "FROM retirada r JOIN item_retirada ir ON ir.retirada_id = r.id WHERE r.estornada_em IS NULL "
            + "GROUP BY r.pedido_id, ir.produto_id) l";

    /** A devolucao abate primeiro o que ainda nao tinha saido. */
    private static final String PENDENTE =
            "GREATEST(0, i.quantidade - i.quantidade_devolvida - COALESCE(l.quantidade, 0))";

    @Autowired
    private JdbcTemplate jdbcTemplate;

    public boolean marcada(int vendaId) {
        return Boolean.TRUE.equals(jdbcTemplate.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM retirada_pedido WHERE pedido_id = ?)", Boolean.class, vendaId));
    }

    public void marcar(int vendaId, int funcionarioId) {
        jdbcTemplate.update("INSERT INTO retirada_pedido (pedido_id, usuario_id) VALUES (?, ?) "
                + "ON CONFLICT (pedido_id) DO NOTHING", vendaId, funcionarioId);
    }

    /** So sem nenhuma retirada, nem estornada: o historico fica. */
    public boolean desmarcar(int vendaId) {
        return jdbcTemplate.update("DELETE FROM retirada_pedido WHERE pedido_id = ? AND NOT EXISTS "
                + "(SELECT 1 FROM retirada WHERE pedido_id = ?)", vendaId, vendaId) == 1;
    }

    public List<Retirada.Saldo> saldos(int vendaId) {
        return jdbcTemplate.query("SELECT i.produto_id, p.nome, i.quantidade, i.quantidade_devolvida, "
                        + "COALESCE(l.quantidade, 0) AS levado, " + PENDENTE + " AS pendente FROM item_pedido i "
                        + "JOIN produto p ON p.id = i.produto_id LEFT JOIN " + LEVADO
                        + " ON l.pedido_id = i.pedido_id AND l.produto_id = i.produto_id "
                        + "WHERE i.pedido_id = ? ORDER BY p.nome",
                (rs, rowNum) -> new Retirada.Saldo(rs.getInt("produto_id"), rs.getString("nome"),
                        Quantidade.ler(rs, "quantidade"), Quantidade.ler(rs, "quantidade_devolvida"), Quantidade.ler(rs, "levado"),
                        Quantidade.ler(rs, "pendente")), vendaId);
    }

    public List<Retirada.Registro> listar(int vendaId) {
        return jdbcTemplate.query("SELECT r.*, u.nome AS funcionario FROM retirada r JOIN usuario u "
                        + "ON u.id = r.usuario_id WHERE r.pedido_id = ? ORDER BY r.data, r.id",
                (rs, rowNum) -> new Retirada.Registro(rs.getInt("id"), rs.getTimestamp("data").toLocalDateTime(),
                        rs.getString("funcionario"), rs.getString("retirado_por"), rs.getString("observacao"),
                        rs.getTimestamp("estornada_em") != null, itens(rs.getInt("id"))), vendaId);
    }

    private List<Retirada.Item> itens(int retiradaId) {
        return jdbcTemplate.query("SELECT i.produto_id, p.nome, i.quantidade FROM item_retirada i JOIN produto p "
                        + "ON p.id = i.produto_id WHERE i.retirada_id = ? ORDER BY p.nome",
                (rs, rowNum) -> new Retirada.Item(rs.getInt(1), rs.getString(2), Quantidade.ler(rs, 3)), retiradaId);
    }

    /** Vendas com algo ainda por retirar, da mais antiga para a mais nova. */
    public List<Retirada.Aberta> abertas() {
        return jdbcTemplate.query("SELECT p.id, c.nome AS cliente, p.data, p.data_entrega, SUM(i.quantidade) AS vendida, "
                        + "SUM(" + PENDENTE + ") AS pendente FROM retirada_pedido rp "
                        + "JOIN pedido p ON p.id = rp.pedido_id LEFT JOIN cliente c ON c.id = p.cliente_id "
                        + "JOIN item_pedido i ON i.pedido_id = p.id LEFT JOIN " + LEVADO
                        + " ON l.pedido_id = i.pedido_id AND l.produto_id = i.produto_id "
                        + "WHERE p.cancelada_em IS NULL GROUP BY p.id, c.nome, p.data, p.data_entrega "
                        + "HAVING SUM(" + PENDENTE + ") > 0 ORDER BY p.data_entrega NULLS LAST, p.data, p.id",
                (rs, rowNum) -> new Retirada.Aberta(rs.getInt("id"), rs.getString("cliente"),
                        rs.getTimestamp("data").toLocalDateTime(), Quantidade.ler(rs, "vendida"), Quantidade.ler(rs, "pendente"),
                        rs.getObject("data_entrega", java.time.LocalDate.class)));
    }

    public int inserir(int vendaId, int funcionarioId, String retiradoPor, String observacao) {
        return jdbcTemplate.queryForObject("INSERT INTO retirada (pedido_id, usuario_id, retirado_por, observacao) "
                + "VALUES (?, ?, ?, ?) RETURNING id", Integer.class, vendaId, funcionarioId, retiradoPor, observacao);
    }

    public void inserirItem(int retiradaId, int produtoId, BigDecimal quantidade) {
        jdbcTemplate.update("INSERT INTO item_retirada (retirada_id, produto_id, quantidade) VALUES (?, ?, ?)",
                retiradaId, produtoId, quantidade);
    }

    public Optional<Integer> vendaDaRetirada(int retiradaId) {
        return jdbcTemplate.queryForList("SELECT pedido_id FROM retirada WHERE id = ?", Integer.class, retiradaId)
                .stream().findFirst();
    }

    public boolean estornar(int retiradaId, int funcionarioId) {
        return jdbcTemplate.update("UPDATE retirada SET estornada_em = clock_timestamp(), estornada_por = ? "
                + "WHERE id = ? AND estornada_em IS NULL", funcionarioId, retiradaId) == 1;
    }
}
