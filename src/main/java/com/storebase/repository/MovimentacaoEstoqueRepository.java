package com.storebase.repository;

import com.storebase.util.Quantidade;
import com.storebase.util.Dinheiro;
import java.math.BigDecimal;
import com.storebase.model.Kardex;
import com.storebase.model.OrigemEstoque;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Date;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/** So consulta: quem grava e o ProdutoRepository.movimentarEstoque. */
@Repository
public class MovimentacaoEstoqueRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    public List<Kardex.Movimento> listar(int produtoId, LocalDate dataInicio, LocalDate dataFim) {
        String sql = "SELECT m.*, u.nome AS funcionario, e.numero AS documento "
                + "FROM movimentacao_estoque m LEFT JOIN usuario u ON u.id = m.usuario_id LEFT JOIN entrada_nota e ON e.id = m.entrada_id "
                + "WHERE m.produto_id = ? AND DATE(m.data) BETWEEN ? AND ? ORDER BY m.id";
        return jdbcTemplate.query(sql, (rs, rowNum) -> new Kardex.Movimento(rs.getLong("id"),
                rs.getTimestamp("data").toLocalDateTime(), OrigemEstoque.Tipo.valueOf(rs.getString("tipo")),
                Quantidade.ler(rs, "quantidade"), Quantidade.ler(rs, "saldo"), Dinheiro.ler(rs, "custo_unitario"),
                rs.getObject("pedido_id", Integer.class), rs.getObject("devolucao_id", Integer.class),
                rs.getObject("entrada_id", Integer.class), rs.getString("documento"), rs.getString("funcionario"),
                rs.getString("motivo")), produtoId, Date.valueOf(dataInicio), Date.valueOf(dataFim));
    }

    /** Estoque no fim do dia anterior. Zero quando o historico ainda nao tinha comecado. */
    public BigDecimal buscarSaldoAntes(int produtoId, LocalDate data) {
        return jdbcTemplate.queryForList("SELECT saldo FROM movimentacao_estoque WHERE produto_id = ? "
                + "AND DATE(data) < ? ORDER BY id DESC LIMIT 1", BigDecimal.class, produtoId, Date.valueOf(data))
                .stream().findFirst().map(Quantidade::normalizar).orElse(Quantidade.ZERO);
    }

    public Optional<LocalDateTime> buscarInicio(int produtoId) {
        return jdbcTemplate.queryForList("SELECT data FROM movimentacao_estoque WHERE produto_id = ? "
                + "ORDER BY id LIMIT 1", LocalDateTime.class, produtoId).stream().findFirst();
    }

    /** O que ja estava no estoque quando o historico comecou (INICIAL) e saldo inicial, e nao entrada. */
    public List<Kardex.Resumo> resumir(LocalDate dataInicio, LocalDate dataFim) {
        String sql = "WITH m AS (SELECT produto_id, quantidade, DATE(data) < ? OR tipo = 'INICIAL' AS antes "
                + "FROM movimentacao_estoque WHERE DATE(data) <= ? AND tipo <> 'TRANSFERENCIA') " // nao muda o total
                + "SELECT p.id, p.nome, p.codigo, p.categoria, "
                + "COALESCE(SUM(m.quantidade) FILTER (WHERE m.antes), 0) AS saldo_inicial, "
                + "COALESCE(SUM(m.quantidade) FILTER (WHERE NOT m.antes AND m.quantidade > 0), 0) AS entradas, "
                + "COALESCE(-SUM(m.quantidade) FILTER (WHERE NOT m.antes AND m.quantidade < 0), 0) AS saidas, "
                + "COALESCE(SUM(m.quantidade), 0) AS saldo_final "
                + "FROM produto p LEFT JOIN m ON m.produto_id = p.id GROUP BY p.id "
                + "HAVING (p.ativo AND NOT p.kit) OR COUNT(*) FILTER (WHERE NOT m.antes) > 0 ORDER BY p.nome, p.id";
        return jdbcTemplate.query(sql, (rs, rowNum) -> new Kardex.Resumo(rs.getInt("id"), rs.getString("nome"),
                rs.getString("codigo"), rs.getString("categoria"), Quantidade.ler(rs, "saldo_inicial"), Quantidade.ler(rs, "entradas"),
                Quantidade.ler(rs, "saidas"), Quantidade.ler(rs, "saldo_final")), Date.valueOf(dataInicio), Date.valueOf(dataFim));
    }
}
