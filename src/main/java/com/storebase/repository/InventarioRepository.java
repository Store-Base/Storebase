package com.storebase.repository;

import com.storebase.util.Quantidade;
import java.math.BigDecimal;
import com.storebase.model.Localizacao;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Repository
public class InventarioRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    public enum Status { ABERTO, APLICADO, CANCELADO }

    public record Inventario(int id, String categoria, String observacao, Status status,
                             LocalDateTime abertoEm, String abertoPor, LocalDateTime fechadoEm, String fechadoPor,
                             int itens) {
    }

    /** @param sistema o estoque que havia quando o produto foi contado */
    public record Item(int produtoId, String nome, String codigo, BigDecimal contado, BigDecimal sistema,
                       Localizacao local) {
    }

    public record Faltante(int produtoId, String nome, String codigo, BigDecimal sistema, Localizacao local) {
    }

    /**
     * A ordem das prateleiras, para contar andando pela loja: os numeros na ordem dos numeros (2 antes de 10) e quem
     * nao tem lugar no fim.
     */
    private static String ordemDoLugar(String apelido) {
        return Stream.of("corredor", "prateleira", "gaveta").map(campo -> apelido + "." + campo)
                .map(coluna -> "substring(" + coluna + " FROM '\\d{1,9}')::int NULLS LAST, " + coluna + " NULLS LAST")
                .collect(Collectors.joining(", "));
    }

    private static Localizacao local(ResultSet rs) throws SQLException {
        return new Localizacao(rs.getString("corredor"), rs.getString("prateleira"), rs.getString("gaveta"));
    }

    private static final String SELECT = "SELECT i.*, a.nome AS aberto_nome, f.nome AS fechado_nome, "
            + "(SELECT COUNT(*) FROM item_inventario x WHERE x.inventario_id = i.id) AS itens FROM inventario i "
            + "LEFT JOIN usuario a ON a.id = i.aberto_por "
            + "LEFT JOIN usuario f ON f.id = i.fechado_por ";

    private static final RowMapper<Inventario> MAPPER = (rs, rowNum) -> new Inventario(rs.getInt("id"),
            rs.getString("categoria"), rs.getString("observacao"),
            Status.valueOf(rs.getString("status")), rs.getObject("aberto_em", LocalDateTime.class),
            rs.getString("aberto_nome"), rs.getObject("fechado_em", LocalDateTime.class),
            rs.getString("fechado_nome"), rs.getInt("itens"));

    public List<Inventario> listar() {
        return jdbcTemplate.query(SELECT + "ORDER BY i.id DESC", MAPPER);
    }

    public Optional<Inventario> buscar(int id) {
        return jdbcTemplate.query(SELECT + "WHERE i.id = ?", MAPPER, id).stream().findFirst();
    }

    /** Ate o fim da transacao, para contar, aplicar e cancelar nao se cruzarem. */
    public void travar(int id) {
        jdbcTemplate.queryForList("SELECT id FROM inventario WHERE id = ? FOR UPDATE", Integer.class, id);
    }

    public int abrir(String categoria, String observacao, int funcionarioId) {
        Integer id = jdbcTemplate.queryForObject("INSERT INTO inventario (categoria, observacao, aberto_por) "
                + "VALUES (?, ?, ?) RETURNING id", Integer.class, categoria, observacao, funcionarioId);
        return id == null ? 0 : id;
    }

    public List<Item> listarItens(int id) {
        return jdbcTemplate.query("SELECT x.*, p.nome, p.codigo, p.corredor, p.prateleira, p.gaveta "
                + "FROM item_inventario x JOIN produto p ON p.id = x.produto_id WHERE x.inventario_id = ? ORDER BY "
                + ordemDoLugar("p") + ", p.nome, p.id",
                (rs, rowNum) -> new Item(rs.getInt("produto_id"), rs.getString("nome"), rs.getString("codigo"),
                        Quantidade.ler(rs, "contado"), Quantidade.ler(rs, "sistema"), local(rs)), id);
    }

    /** Produtos com estoque que ainda nao foram contados. */
    public List<Faltante> listarNaoContados(int id, String categoria) {
        return jdbcTemplate.query("SELECT p.id, p.nome, p.codigo, p.estoque_disponivel, p.corredor, "
                        + "p.prateleira, p.gaveta FROM (SELECT pr.*, "
                        + EstoqueSql.disponivel("pr") + " AS estoque_disponivel FROM produto pr) p "
                        + "WHERE p.ativo AND NOT p.kit AND p.estoque_disponivel > 0 "
                        + "AND (CAST(? AS VARCHAR) IS NULL OR p.categoria = ?) "
                        + "AND NOT EXISTS (SELECT 1 FROM item_inventario x WHERE x.inventario_id = ? "
                        + "AND x.produto_id = p.id) ORDER BY " + ordemDoLugar("p") + ", p.nome, p.id",
                (rs, rowNum) -> new Faltante(rs.getInt("id"), rs.getString("nome"), rs.getString("codigo"),
                        Quantidade.ler(rs, "estoque_disponivel"), local(rs)), categoria, categoria, id);
    }

    /** @param somar verdadeiro na leitura do leitor; falso quando a pessoa digita o total contado */
    public void contar(int id, int produtoId, BigDecimal quantidade, boolean somar, BigDecimal sistema) {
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
