package com.storebase.repository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public class InventarioRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    public enum Status { ABERTO, APLICADO, CANCELADO }

    public record Inventario(int id, int lojaId, String loja, String categoria, String observacao, Status status,
                             LocalDateTime abertoEm, String abertoPor, LocalDateTime fechadoEm, String fechadoPor,
                             int itens) {
    }

    /** @param sistema o estoque que havia quando o produto foi contado */
    public record Item(int produtoId, String nome, String codigo, int contado, int sistema) {
    }

    public record Faltante(int produtoId, String nome, String codigo, int sistema) {
    }

    private static final String SELECT = "SELECT i.*, l.nome AS loja, a.nome AS aberto_nome, f.nome AS fechado_nome, "
            + "(SELECT COUNT(*) FROM item_inventario x WHERE x.inventario_id = i.id) AS itens FROM inventario i "
            + "JOIN loja l ON l.id = i.loja_id LEFT JOIN usuario a ON a.id = i.aberto_por "
            + "LEFT JOIN usuario f ON f.id = i.fechado_por ";

    private static final RowMapper<Inventario> MAPPER = (rs, rowNum) -> new Inventario(rs.getInt("id"),
            rs.getInt("loja_id"), rs.getString("loja"), rs.getString("categoria"), rs.getString("observacao"),
            Status.valueOf(rs.getString("status")), rs.getObject("aberto_em", LocalDateTime.class),
            rs.getString("aberto_nome"), rs.getObject("fechado_em", LocalDateTime.class),
            rs.getString("fechado_nome"), rs.getInt("itens"));

    public List<Inventario> listar(int lojaId) {
        return jdbcTemplate.query(SELECT + "WHERE i.loja_id = ? ORDER BY i.id DESC", MAPPER, lojaId);
    }

    public Optional<Inventario> buscar(int id) {
        return jdbcTemplate.query(SELECT + "WHERE i.id = ?", MAPPER, id).stream().findFirst();
    }

    /** Ate o fim da transacao, para contar, aplicar e cancelar nao se cruzarem. */
    public void travar(int id) {
        jdbcTemplate.queryForList("SELECT id FROM inventario WHERE id = ? FOR UPDATE", Integer.class, id);
    }

    public int abrir(int lojaId, String categoria, String observacao, int funcionarioId) {
        Integer id = jdbcTemplate.queryForObject("INSERT INTO inventario (loja_id, categoria, observacao, aberto_por) "
                + "VALUES (?, ?, ?, ?) RETURNING id", Integer.class, lojaId, categoria, observacao, funcionarioId);
        return id == null ? 0 : id;
    }

    public List<Item> listarItens(int id) {
        return jdbcTemplate.query("SELECT x.*, p.nome, p.codigo FROM item_inventario x "
                + "JOIN produto p ON p.id = x.produto_id WHERE x.inventario_id = ? ORDER BY p.nome, p.id",
                (rs, rowNum) -> new Item(rs.getInt("produto_id"), rs.getString("nome"), rs.getString("codigo"),
                        rs.getInt("contado"), rs.getInt("sistema")), id);
    }

    /** Produtos com estoque na loja que ainda nao foram contados. */
    public List<Faltante> listarNaoContados(int id, int lojaId, String categoria) {
        return jdbcTemplate.query("SELECT p.id, p.nome, p.codigo, p.estoque_na_loja FROM (SELECT pr.*, "
                        + EstoqueSql.naLoja("pr", lojaId) + " AS estoque_na_loja FROM produto pr) p "
                        + "WHERE p.ativo AND NOT p.kit AND p.estoque_na_loja > 0 "
                        + "AND (CAST(? AS VARCHAR) IS NULL OR p.categoria = ?) "
                        + "AND NOT EXISTS (SELECT 1 FROM item_inventario x WHERE x.inventario_id = ? "
                        + "AND x.produto_id = p.id) ORDER BY p.nome, p.id",
                (rs, rowNum) -> new Faltante(rs.getInt("id"), rs.getString("nome"), rs.getString("codigo"),
                        rs.getInt("estoque_na_loja")), categoria, categoria, id);
    }

    /** @param somar verdadeiro na leitura do leitor; falso quando a pessoa digita o total contado */
    public void contar(int id, int produtoId, int quantidade, boolean somar, int sistema) {
        jdbcTemplate.update("INSERT INTO item_inventario AS x (inventario_id, produto_id, contado, sistema) "
                + "VALUES (?, ?, ?, ?) ON CONFLICT (inventario_id, produto_id) DO UPDATE SET contado = "
                + (somar ? "x.contado + " : "") + "excluded.contado, sistema = excluded.sistema",
                id, produtoId, quantidade, sistema);
    }

    public void remover(int id, int produtoId) {
        jdbcTemplate.update("DELETE FROM item_inventario WHERE inventario_id = ? AND produto_id = ?", id, produtoId);
    }

    public void encerrar(int id, Status status, int funcionarioId) {
        jdbcTemplate.update("UPDATE inventario SET status = ?, fechado_em = clock_timestamp(), fechado_por = ? "
                + "WHERE id = ?", status.name(), funcionarioId, id);
    }
}
