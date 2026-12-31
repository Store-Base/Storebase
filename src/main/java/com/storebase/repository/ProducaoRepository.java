package com.storebase.repository;

import com.storebase.util.Quantidade;
import com.storebase.model.Producao;
import com.storebase.util.Dinheiro;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public class ProducaoRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private final RowMapper<Producao.Receita> receita = (rs, n) -> new Producao.Receita(rs.getInt("id"),
            rs.getInt("produto_id"), rs.getString("produto"), Quantidade.ler(rs, "rendimento"),
            rs.getBigDecimal("perda_percentual"), Dinheiro.ler(rs, "outros_custos"), rs.getString("observacao"),
            itens(rs.getInt("id")));

    private static final String RECEITA = "SELECT r.*, p.nome AS produto FROM receita r "
            + "JOIN produto p ON p.id = r.produto_id ";

    public List<Producao.Receita> listar() {
        return jdbcTemplate.query(RECEITA + "ORDER BY p.nome", receita);
    }

    public void travarReceita(int id) {
        if (jdbcTemplate.queryForList("SELECT id FROM receita WHERE id=? FOR UPDATE", Integer.class, id).isEmpty())
            throw new IllegalArgumentException("Receita não encontrada.");
    }

    public Optional<Producao.Receita> buscar(int id) {
        return jdbcTemplate.query(RECEITA + "WHERE r.id = ?", receita, id).stream().findFirst();
    }

    private List<Producao.Ingrediente> itens(int receitaId) {
        return jdbcTemplate.query("SELECT i.produto_id, i.quantidade, p.nome, p.unidade_tributavel, p.custo, "
                + "p.quantidade_estoque FROM receita_item i JOIN produto p ON p.id = i.produto_id "
                + "WHERE i.receita_id = ? ORDER BY p.nome", (rs, n) -> new Producao.Ingrediente(rs.getInt("produto_id"),
                rs.getString("nome"), rs.getString("unidade_tributavel"), Quantidade.ler(rs, "quantidade"),
                Dinheiro.ler(rs, "custo"), Quantidade.ler(rs, "quantidade_estoque")), receitaId);
    }

    public boolean existeOutra(int produtoId, Integer id) {
        return jdbcTemplate.queryForObject("SELECT EXISTS (SELECT 1 FROM receita WHERE produto_id = ? "
                + "AND id <> COALESCE(?, 0))", Boolean.class, produtoId, id);
    }

    /** @param id nulo cria */
    public int salvar(Integer id, Producao.ReceitaEntrada r) {
        if (id == null) {
            id = jdbcTemplate.queryForObject("INSERT INTO receita (produto_id, rendimento, perda_percentual, "
                    + "outros_custos, observacao) VALUES (?, ?, ?, ?, ?) RETURNING id", Integer.class, r.produtoId(),
                    r.rendimento(), r.perdaPercentual(), r.outrosCustos(), r.observacao());
        } else {
            jdbcTemplate.update("UPDATE receita SET produto_id = ?, rendimento = ?, perda_percentual = ?, "
                    + "outros_custos = ?, observacao = ? WHERE id = ?", r.produtoId(), r.rendimento(),
                    r.perdaPercentual(), r.outrosCustos(), r.observacao(), id);
            jdbcTemplate.update("DELETE FROM receita_item WHERE receita_id = ?", id);
        }
        for (Producao.ItemEntrada item : r.itens()) {
            jdbcTemplate.update("INSERT INTO receita_item (receita_id, produto_id, quantidade) VALUES (?, ?, ?)", id,
                    item.produtoId(), item.quantidade());
        }
        return id;
    }

    public void excluir(int id) {
        jdbcTemplate.update("DELETE FROM receita WHERE id = ?", id);
    }

    /** De quem o produto veio por ultimo, para o pedido de compra do que falta. */
    public Integer ultimoFornecedor(int produtoId) {
        return jdbcTemplate.queryForList("SELECT e.fornecedor_id FROM item_entrada_nota i JOIN entrada_nota e "
                + "ON e.id = i.entrada_id WHERE i.produto_id = ? AND e.fornecedor_id IS NOT NULL "
                + "ORDER BY i.id DESC LIMIT 1", Integer.class, produtoId).stream().findFirst().orElse(null);
    }

    public int inserir(int produtoId, int lotes, BigDecimal quantidade, BigDecimal materiais, BigDecimal outros,
                       BigDecimal unitario, int usuarioId) {
        return jdbcTemplate.queryForObject("INSERT INTO producao (produto_id, lotes, quantidade, custo_materiais, "
                + "outros_custos, custo_unitario, usuario_id) VALUES (?, ?, ?, ?, ?, ?, ?) RETURNING id",
                Integer.class, produtoId, lotes, quantidade, materiais, outros, unitario, usuarioId);
    }

    public void inserirItem(int producaoId, int produtoId, BigDecimal quantidade, BigDecimal custo) {
        jdbcTemplate.update("INSERT INTO producao_item (producao_id, produto_id, quantidade, custo_unitario) "
                + "VALUES (?, ?, ?, ?)", producaoId, produtoId, quantidade, custo);
    }

    public List<Producao.Feita> historico() {
        return jdbcTemplate.query("SELECT d.*, p.nome AS produto, u.nome AS funcionario FROM producao d "
                + "JOIN produto p ON p.id = d.produto_id JOIN usuario u ON u.id = d.usuario_id "
                + "ORDER BY d.id DESC LIMIT 200", (rs, n) -> new Producao.Feita(rs.getInt("id"),
                rs.getString("produto"), rs.getObject("data", LocalDateTime.class), rs.getInt("lotes"),
                Quantidade.ler(rs, "quantidade"), Dinheiro.ler(rs, "custo_materiais"), Dinheiro.ler(rs, "outros_custos"),
                Dinheiro.ler(rs, "custo_unitario"), rs.getString("funcionario")));
    }
}
