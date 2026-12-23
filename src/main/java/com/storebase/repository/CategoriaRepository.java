package com.storebase.repository;

import com.storebase.model.Categoria;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Repository
public class CategoriaRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private static final String SELECT_BASE =
            "SELECT c.id, c.nome, c.limite_desconto, "
            + "(SELECT COUNT(*) FROM produto p WHERE p.categoria = c.nome) AS produtos FROM categoria c ";

    private static final RowMapper<Categoria> MAPPER = (rs, rowNum) -> new Categoria(
            rs.getInt("id"), rs.getString("nome"), rs.getBigDecimal("limite_desconto"), rs.getInt("produtos"));

    public List<Categoria> listar() {
        return jdbcTemplate.query(SELECT_BASE + "ORDER BY c.nome", MAPPER);
    }

    public Optional<Categoria> buscarPorId(int id) {
        return jdbcTemplate.query(SELECT_BASE + "WHERE c.id = ?", MAPPER, id).stream().findFirst();
    }

    /** Sem diferenciar maiusculas de minusculas. */
    public Optional<Categoria> buscarPorNome(String nome) {
        return jdbcTemplate.query(SELECT_BASE + "WHERE LOWER(c.nome) = LOWER(?)", MAPPER, nome).stream().findFirst();
    }

    /** Limite de desconto em % por nome da categoria. So traz as que tem limite. */
    public Map<String, BigDecimal> buscarLimites() {
        Map<String, BigDecimal> limites = new HashMap<>();
        jdbcTemplate.query("SELECT nome, limite_desconto FROM categoria WHERE limite_desconto IS NOT NULL",
                (RowCallbackHandler) rs -> limites.put(rs.getString("nome"), rs.getBigDecimal("limite_desconto")));
        return limites;
    }

    public Integer inserir(Categoria categoria) {
        return jdbcTemplate.queryForObject("INSERT INTO categoria (nome, limite_desconto) VALUES (?, ?) RETURNING id",
                Integer.class, categoria.nome(), categoria.limiteDesconto());
    }

    /** O nome novo passa sozinho para os produtos (ON UPDATE CASCADE). */
    public void atualizar(int id, Categoria categoria) {
        jdbcTemplate.update("UPDATE categoria SET nome = ?, limite_desconto = ? WHERE id = ?",
                categoria.nome(), categoria.limiteDesconto(), id);
    }

    public void excluir(int id) {
        jdbcTemplate.update("DELETE FROM categoria WHERE id = ?", id);
    }
}
