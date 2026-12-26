package com.storebase.repository;

import com.storebase.util.Quantidade;
import com.storebase.util.Dinheiro;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@Repository
public class KitRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    public record Componente(int produtoId, String nome, String codigo, BigDecimal quantidade, BigDecimal custo,
                             BigDecimal precoVenda, BigDecimal estoque) {
    }

    public List<Componente> listarComponentes(int kitId) {
        return jdbcTemplate.query("SELECT ck.quantidade, p.id, p.nome, p.codigo, p.custo, p.preco_venda, "
                        + EstoqueSql.disponivel("p") + " AS estoque_disponivel FROM componente_kit ck "
                        + "JOIN produto p ON p.id = ck.produto_id WHERE ck.kit_id = ? ORDER BY p.nome, p.id",
                (rs, rowNum) -> new Componente(rs.getInt("id"), rs.getString("nome"), rs.getString("codigo"),
                        Quantidade.ler(rs, "quantidade"), Dinheiro.ler(rs, "custo"), Dinheiro.ler(rs, "preco_venda"),
                        Quantidade.ler(rs, "estoque_disponivel")), kitId);
    }

    public List<Integer> listarIds() {
        return jdbcTemplate.queryForList("SELECT id FROM produto WHERE kit ORDER BY NOT ativo, nome", Integer.class);
    }

    public void substituirComponentes(int kitId, List<Map.Entry<Integer, BigDecimal>> componentes) {
        jdbcTemplate.update("DELETE FROM componente_kit WHERE kit_id = ?", kitId);
        componentes.forEach(componente -> jdbcTemplate.update(
                "INSERT INTO componente_kit (kit_id, produto_id, quantidade) VALUES (?, ?, ?)",
                kitId, componente.getKey(), componente.getValue()));
    }
}
