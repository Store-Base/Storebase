package com.storebase.repository;

import com.storebase.util.Quantidade;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

/** O que esta separado no estoque e ainda nao saiu. */
@Repository
public class ReservaRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    public BigDecimal reservado(int produtoId) {
        return jdbcTemplate.queryForObject("SELECT COALESCE(SUM(quantidade), 0) FROM reserva_estoque "
                + "WHERE produto_id = ?", BigDecimal.class, produtoId);
    }

    /** Quanto de cada produto esta separado para a ordem. */
    public Map<Integer, BigDecimal> daOrdem(int ordemId) {
        Map<Integer, BigDecimal> reservas = new HashMap<>();
        jdbcTemplate.query("SELECT produto_id, quantidade FROM reserva_estoque WHERE origem = 'ORDEM' "
                + "AND origem_id = ?", rs -> {
                    reservas.put(rs.getInt(1), Quantidade.ler(rs, 2));
                }, ordemId);
        return reservas;
    }

    public void reservarParaOrdem(int ordemId, int produtoId, BigDecimal quantidade) {
        jdbcTemplate.update("INSERT INTO reserva_estoque (origem, origem_id, produto_id, quantidade) "
                + "VALUES ('ORDEM', ?, ?, ?) ON CONFLICT (origem, origem_id, produto_id) "
                + "DO UPDATE SET quantidade = EXCLUDED.quantidade", ordemId, produtoId, quantidade);
    }

    public void liberarOrdem(int ordemId) {
        jdbcTemplate.update("DELETE FROM reserva_estoque WHERE origem = 'ORDEM' AND origem_id = ?", ordemId);
    }

    /** Depois de mudar as pecas da ordem, a reserva nao passa do que ela ainda pede. */
    public void apararOrdem(int ordemId) {
        jdbcTemplate.update("DELETE FROM reserva_estoque r WHERE r.origem = 'ORDEM' AND r.origem_id = ? "
                + "AND NOT EXISTS (SELECT 1 FROM item_ordem_servico i WHERE i.ordem_id = r.origem_id "
                + "AND i.produto_id = r.produto_id)", ordemId);
        jdbcTemplate.update("UPDATE reserva_estoque r SET quantidade = i.quantidade FROM item_ordem_servico i "
                + "WHERE r.origem = 'ORDEM' AND r.origem_id = ? AND i.ordem_id = r.origem_id "
                + "AND i.produto_id = r.produto_id AND r.quantidade > i.quantidade", ordemId);
    }
}
