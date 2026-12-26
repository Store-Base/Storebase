package com.storebase.repository;

import com.storebase.model.LeveJunto;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Repository
public class LeveJuntoRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    public List<LeveJunto.Par> listar() {
        return jdbcTemplate.query("SELECT l.produto_id, a.nome AS produto, l.sugerido_id, b.nome AS sugerido "
                        + "FROM leve_junto l JOIN produto a ON a.id = l.produto_id "
                        + "JOIN produto b ON b.id = l.sugerido_id ORDER BY a.nome, b.nome",
                (rs, rowNum) -> new LeveJunto.Par(rs.getInt("produto_id"), rs.getString("produto"),
                        rs.getInt("sugerido_id"), rs.getString("sugerido")));
    }

    public void inserir(int produtoId, int sugeridoId) {
        jdbcTemplate.update("INSERT INTO leve_junto (produto_id, sugerido_id) VALUES (?, ?) ON CONFLICT DO NOTHING",
                produtoId, sugeridoId);
    }

    public void excluir(int produtoId, int sugeridoId) {
        jdbcTemplate.update("DELETE FROM leve_junto WHERE produto_id = ? AND sugerido_id = ?", produtoId, sugeridoId);
    }

    /**
     * Os pares fixos primeiro, depois o que mais saiu junto em pelo menos duas vendas do ultimo ano. Quem chama tira
     * o que ja esta no carrinho e o que nao tem estoque.
     */
    public List<LeveJunto.Sugestao> sugerir(List<Integer> produtos) {
        String marcas = String.join(", ", Collections.nCopies(produtos.size(), "?"));
        List<Object> valores = new ArrayList<>(produtos);
        valores.addAll(produtos);
        return jdbcTemplate.query("SELECT id, fixo, vezes FROM ("
                        + "SELECT DISTINCT sugerido_id AS id, TRUE AS fixo, 0 AS vezes FROM leve_junto "
                        + "WHERE produto_id IN (" + marcas + ") "
                        + "UNION ALL "
                        + "SELECT b.produto_id, FALSE, COUNT(DISTINCT b.pedido_id)::int FROM item_pedido a "
                        + "JOIN item_pedido b ON b.pedido_id = a.pedido_id AND b.produto_id <> a.produto_id "
                        + "JOIN pedido v ON v.id = a.pedido_id AND v.cancelada_em IS NULL "
                        + "AND v.data >= CURRENT_DATE - 365 "
                        + "WHERE a.produto_id IN (" + marcas + ") GROUP BY b.produto_id "
                        + "HAVING COUNT(DISTINCT b.pedido_id) >= 2) s "
                        + "ORDER BY fixo DESC, vezes DESC, id LIMIT 40",
                (rs, rowNum) -> new LeveJunto.Sugestao(rs.getInt("id"), rs.getBoolean("fixo"), rs.getInt("vezes")),
                valores.toArray());
    }
}
