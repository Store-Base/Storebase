package com.storebase.repository;

import com.storebase.util.Dinheiro;
import java.math.BigDecimal;
import com.storebase.model.HistoricoPreco;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public class HistoricoPrecoRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private static final RowMapper<HistoricoPreco> MAPPER = (rs, rowNum) -> {
        HistoricoPreco h = new HistoricoPreco();
        h.setId(rs.getInt("id"));
        h.setProdutoId(rs.getInt("produto_id"));
        h.setPrecoAnterior(Dinheiro.ler(rs, "preco_anterior"));
        h.setPrecoNovo(Dinheiro.ler(rs, "preco_novo"));
        h.setCustoAnterior(Dinheiro.ler(rs, "custo_anterior"));
        h.setCustoNovo(Dinheiro.ler(rs, "custo_novo"));
        h.setDataAlteracao(rs.getTimestamp("data_alteracao").toLocalDateTime());
        return h;
    };

    public void registrar(int produtoId, BigDecimal precoAnterior, BigDecimal precoNovo,
                           BigDecimal custoAnterior, BigDecimal custoNovo) {
        String sql = "INSERT INTO historico_preco_produto (produto_id, preco_anterior, preco_novo, custo_anterior, custo_novo) VALUES (?, ?, ?, ?, ?)";
        jdbcTemplate.update(sql, produtoId, precoAnterior, precoNovo, custoAnterior, custoNovo);
    }

    public List<HistoricoPreco> listarPorProduto(int produtoId) {
        String sql = "SELECT * FROM historico_preco_produto WHERE produto_id = ? ORDER BY data_alteracao DESC";
        return jdbcTemplate.query(sql, MAPPER, produtoId);
    }
}
