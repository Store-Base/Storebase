package com.storebase.repository;

import com.storebase.util.Quantidade;
import com.storebase.util.Dinheiro;
import java.math.BigDecimal;
import com.storebase.model.Devolucao;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public class DevolucaoRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private static final String SELECT_BASE = "SELECT d.*, c.nome AS cliente, c.cpf AS documento, "
            + "u.nome AS funcionario FROM devolucao d JOIN usuario u ON d.usuario_id = u.id "
            + "LEFT JOIN cliente c ON d.cliente_id = c.id ";

    private final RowMapper<Devolucao> mapper = (rs, rowNum) -> new Devolucao(rs.getInt("id"),
            rs.getInt("pedido_id"), rs.getTimestamp("data").toLocalDateTime(), rs.getString("cliente"),
            rs.getString("documento"), rs.getString("funcionario"), Dinheiro.ler(rs, "valor_dinheiro"),
            Dinheiro.ler(rs, "valor_credito"), Dinheiro.ler(rs, "valor_abatido"), rs.getString("motivo"),
            listarItens(rs.getInt("id")));

    /** Segura a venda ate o fim da transacao: duas devolucoes dela nao correm juntas. */
    public void travarVenda(int vendaId) {
        jdbcTemplate.queryForList("SELECT id FROM pedido WHERE id = ? FOR UPDATE", vendaId);
    }

    public BigDecimal somarDinheiro(int vendaId) {
        BigDecimal total = jdbcTemplate.queryForObject(
                "SELECT COALESCE(SUM(valor_dinheiro), 0) FROM devolucao WHERE pedido_id = ?", BigDecimal.class, vendaId);
        return total == null ? Dinheiro.ZERO : total;
    }

    public int inserir(int vendaId, Integer clienteId, int funcionarioId, BigDecimal dinheiro, BigDecimal credito,
                       BigDecimal abatido, String motivo) {
        Integer id = jdbcTemplate.queryForObject("INSERT INTO devolucao (pedido_id, cliente_id, usuario_id, "
                + "valor_dinheiro, valor_credito, valor_abatido, motivo) VALUES (?, ?, ?, ?, ?, ?, ?) RETURNING id",
                Integer.class, vendaId, clienteId, funcionarioId, dinheiro, credito, abatido, motivo);
        jdbcTemplate.update("UPDATE pedido SET valor_devolvido = valor_devolvido + ? WHERE id = ?",
                dinheiro.add(credito).add(abatido), vendaId);
        return id == null ? 0 : id;
    }

    public void inserirItem(int devolucaoId, int vendaId, Devolucao.ItemPedido item, BigDecimal valor) {
        jdbcTemplate.update("INSERT INTO item_devolucao (devolucao_id, produto_id, quantidade, valor, voltou_estoque) "
                + "VALUES (?, ?, ?, ?, ?)", devolucaoId, item.produtoId(), item.quantidade(), valor,
                item.voltaEstoque());
        jdbcTemplate.update("UPDATE item_pedido SET quantidade_devolvida = quantidade_devolvida + ?, "
                + "valor_devolvido = valor_devolvido + ? WHERE pedido_id = ? AND produto_id = ?",
                item.quantidade(), valor, vendaId, item.produtoId());
    }

    public Optional<Devolucao> buscarPorId(int id) {
        return jdbcTemplate.query(SELECT_BASE + "WHERE d.id = ?", mapper, id).stream().findFirst();
    }

    public List<Devolucao> listar() {
        return jdbcTemplate.query(SELECT_BASE + "ORDER BY d.id DESC", mapper);
    }

    private List<Devolucao.Item> listarItens(int devolucaoId) {
        return jdbcTemplate.query("SELECT i.*, p.nome, p.codigo FROM item_devolucao i "
                + "JOIN produto p ON i.produto_id = p.id WHERE i.devolucao_id = ? ORDER BY p.nome",
                (rs, rowNum) -> new Devolucao.Item(rs.getInt("produto_id"), rs.getString("nome"),
                        rs.getString("codigo"), Quantidade.ler(rs, "quantidade"), Dinheiro.ler(rs, "valor"),
                        rs.getBoolean("voltou_estoque")), devolucaoId);
    }
}
