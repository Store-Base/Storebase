package com.storebase.repository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.List;

@Repository
public class ReajusteRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    /** Campo nulo nao filtra. */
    public record Filtro(String categoria, String marca, Integer fornecedorId, Integer modeloId) {
    }

    public record Opcao(int id, String nome) {
    }

    public record Opcoes(List<String> categorias, List<String> marcas, List<Opcao> fornecedores, List<Opcao> modelos) {
    }

    /** O fornecedor de um produto e quem ja entregou ou recebeu pedido dele. */
    public List<Integer> listarProdutos(Filtro filtro) {
        StringBuilder sql = new StringBuilder("SELECT p.id FROM produto p WHERE p.ativo");
        List<Object> parametros = new ArrayList<>();
        if (filtro.categoria() != null) {
            sql.append(" AND p.categoria = ?");
            parametros.add(filtro.categoria());
        }
        if (filtro.marca() != null) {
            sql.append(" AND LOWER(p.marca) = LOWER(?)");
            parametros.add(filtro.marca());
        }
        if (filtro.fornecedorId() != null) {
            sql.append(" AND (EXISTS (SELECT 1 FROM item_entrada_nota i JOIN entrada_nota e ON e.id = i.entrada_id "
                    + "WHERE i.produto_id = p.id AND e.fornecedor_id = ?) OR EXISTS (SELECT 1 FROM item_pedido_compra i "
                    + "JOIN pedido_compra c ON c.id = i.pedido_compra_id WHERE i.produto_id = p.id "
                    + "AND c.status <> 'CANCELADO' AND c.fornecedor_id = ?))");
            parametros.add(filtro.fornecedorId());
            parametros.add(filtro.fornecedorId());
        }
        if (filtro.modeloId() != null) {
            sql.append(" AND p.modelo_id = ?");
            parametros.add(filtro.modeloId());
        }
        sql.append(" ORDER BY p.nome, p.id");
        return jdbcTemplate.queryForList(sql.toString(), Integer.class, parametros.toArray());
    }

    public Opcoes opcoes() {
        return new Opcoes(
                jdbcTemplate.queryForList("SELECT nome FROM categoria ORDER BY nome", String.class),
                jdbcTemplate.queryForList("SELECT MIN(marca) FROM produto WHERE ativo AND marca IS NOT NULL "
                        + "GROUP BY LOWER(marca) ORDER BY 1", String.class),
                jdbcTemplate.query("SELECT id, nome FROM fornecedor ORDER BY nome",
                        (rs, rowNum) -> new Opcao(rs.getInt("id"), rs.getString("nome"))),
                jdbcTemplate.query("SELECT modelo_id, MIN(nome_modelo) AS nome FROM produto WHERE ativo "
                        + "AND modelo_id IS NOT NULL GROUP BY modelo_id ORDER BY 2",
                        (rs, rowNum) -> new Opcao(rs.getInt("modelo_id"), rs.getString("nome"))));
    }
}
