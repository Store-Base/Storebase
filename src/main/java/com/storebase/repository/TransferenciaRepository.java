package com.storebase.repository;

import com.storebase.model.Transferencia;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Repository
public class TransferenciaRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    public int inserir(int origemId, int destinoId, int funcionarioId, String observacao) {
        return jdbcTemplate.queryForObject("INSERT INTO transferencia_estoque (origem_id, destino_id, usuario_id, "
                + "observacao) VALUES (?, ?, ?, ?) RETURNING id", Integer.class, origemId, destinoId, funcionarioId,
                observacao);
    }

    public void inserirItem(int transferenciaId, int produtoId, int quantidade) {
        jdbcTemplate.update("INSERT INTO item_transferencia (transferencia_id, produto_id, quantidade) VALUES (?, ?, ?)",
                transferenciaId, produtoId, quantidade);
    }

    /** Da mais nova para a mais antiga, com os itens numa consulta so. */
    public List<Transferencia> listar() {
        Map<Integer, Transferencia> porId = new LinkedHashMap<>();
        jdbcTemplate.query("SELECT t.id, t.data, t.observacao, o.nome AS origem, d.nome AS destino, "
                + "u.nome AS funcionario FROM transferencia_estoque t JOIN loja o ON o.id = t.origem_id "
                + "JOIN loja d ON d.id = t.destino_id JOIN usuario u ON u.id = t.usuario_id ORDER BY t.id DESC",
                (RowCallbackHandler) rs -> porId.put(rs.getInt("id"), new Transferencia(rs.getInt("id"),
                        rs.getObject("data", LocalDateTime.class), rs.getString("origem"), rs.getString("destino"),
                        rs.getString("funcionario"), rs.getString("observacao"), new ArrayList<>())));
        jdbcTemplate.query("SELECT i.*, p.nome, p.codigo FROM item_transferencia i JOIN produto p ON p.id = i.produto_id "
                + "ORDER BY p.nome", (RowCallbackHandler) rs -> {
            Transferencia transferencia = porId.get(rs.getInt("transferencia_id"));
            if (transferencia != null) {
                transferencia.itens().add(new Transferencia.Item(rs.getInt("produto_id"), rs.getString("nome"),
                        rs.getString("codigo"), rs.getInt("quantidade")));
            }
        });
        return List.copyOf(porId.values());
    }

    /** O produto em cada loja ativa. */
    public List<Transferencia.NaLoja> estoquePorLoja(int produtoId) {
        return jdbcTemplate.query("SELECT l.id, l.nome, CASE WHEN l.id = 1 THEN " + EstoqueSql.naLoja("p", 1)
                + " ELSE COALESCE((SELECT e.quantidade FROM estoque_loja e WHERE e.produto_id = p.id "
                + "AND e.loja_id = l.id), 0) END AS quantidade FROM loja l CROSS JOIN produto p "
                + "WHERE p.id = ? AND l.ativa ORDER BY l.id",
                (rs, rowNum) -> new Transferencia.NaLoja(rs.getInt("id"), rs.getString("nome"), rs.getInt("quantidade")),
                produtoId);
    }
}
