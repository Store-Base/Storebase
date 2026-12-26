package com.storebase.repository;

import com.storebase.util.Quantidade;
import com.storebase.model.NotaFornecedor.Devolucao;
import com.storebase.model.NotaFornecedor.Entrega;
import com.storebase.util.Dinheiro;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.Date;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Repository
public class NotaFornecedorRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    public record Compras(int fornecedorId, String fornecedor, int entradas, BigDecimal valor) {
    }

    /** Um item de uma entrada, com o custo por unidade do estoque. */
    public record ItemComprado(int fornecedorId, int produtoId, String produto, LocalDate data, BigDecimal quantidade,
                               BigDecimal valor) {
    }

    /** Todo fornecedor com compra, pedido ou devolucao no periodo. */
    public List<Compras> compras(LocalDate inicio, LocalDate fim) {
        return jdbcTemplate.query("SELECT f.id, f.nome, COUNT(e.id) AS entradas, "
                        + "COALESCE(SUM(e.valor_total), 0) AS valor FROM fornecedor f "
                        + "LEFT JOIN entrada_nota e ON e.fornecedor_id = f.id AND e.data_entrada::date BETWEEN ? AND ? "
                        + "GROUP BY f.id, f.nome ORDER BY f.nome, f.id",
                (rs, rowNum) -> new Compras(rs.getInt("id"), rs.getString("nome"), rs.getInt("entradas"),
                        Dinheiro.ler(rs, "valor")), Date.valueOf(inicio), Date.valueOf(fim));
    }

    /**
     * Pedidos com previsao no periodo: os recebidos, e os ainda abertos que ja passaram dela.
     */
    public Map<Integer, List<Entrega>> entregas(LocalDate inicio, LocalDate fim) {
        return agrupar("SELECT c.fornecedor_id, c.id, c.previsao, e.data_entrada::date AS recebido, "
                        + "GREATEST(COALESCE(e.data_entrada::date, CURRENT_DATE) - c.previsao, 0) AS atraso "
                        + "FROM pedido_compra c LEFT JOIN entrada_nota e ON e.id = c.entrada_id "
                        + "WHERE c.previsao BETWEEN ? AND ? AND (c.status = 'RECEBIDO' AND e.id IS NOT NULL "
                        + "OR c.status = 'ABERTO' AND c.previsao < CURRENT_DATE) ORDER BY c.previsao, c.id",
                rs -> {
                    Date recebido = rs.getDate("recebido");
                    return new Entrega(rs.getInt("id"), rs.getDate("previsao").toLocalDate(),
                            recebido == null ? null : recebido.toLocalDate(), rs.getInt("atraso"));
                }, inicio, fim);
    }

    public List<ItemComprado> itens(LocalDate inicio, LocalDate fim) {
        return jdbcTemplate.query("SELECT e.fornecedor_id, i.produto_id, p.nome, e.data_entrada::date AS data, "
                        + "i.quantidade, i.valor_total FROM item_entrada_nota i "
                        + "JOIN entrada_nota e ON e.id = i.entrada_id JOIN produto p ON p.id = i.produto_id "
                        + "WHERE e.fornecedor_id IS NOT NULL AND e.data_entrada::date BETWEEN ? AND ? "
                        + "ORDER BY e.data_entrada, i.id",
                (rs, rowNum) -> new ItemComprado(rs.getInt("fornecedor_id"), rs.getInt("produto_id"),
                        rs.getString("nome"), rs.getDate("data").toLocalDate(), Quantidade.ler(rs, "quantidade"),
                        Dinheiro.ler(rs, "valor_total")), Date.valueOf(inicio), Date.valueOf(fim));
    }

    /** As devolucoes das entradas do periodo, para o percentual comparar a mesma compra. */
    public Map<Integer, List<Devolucao>> devolucoes(LocalDate inicio, LocalDate fim) {
        return agrupar("SELECT d.fornecedor_id, d.id, d.data::date AS data, d.valor_total, d.motivo "
                        + "FROM devolucao_fornecedor d JOIN entrada_nota e ON e.id = d.entrada_id "
                        + "WHERE e.data_entrada::date BETWEEN ? AND ? ORDER BY d.id",
                rs -> new Devolucao(rs.getInt("id"), rs.getDate("data").toLocalDate(), Dinheiro.ler(rs, "valor_total"),
                        rs.getString("motivo")), inicio, fim);
    }

    private interface Leitor<T> {
        T ler(java.sql.ResultSet rs) throws java.sql.SQLException;
    }

    private <T> Map<Integer, List<T>> agrupar(String sql, Leitor<T> leitor, LocalDate inicio, LocalDate fim) {
        Map<Integer, List<T>> porFornecedor = new LinkedHashMap<>();
        jdbcTemplate.query(sql, (RowCallbackHandler) rs -> porFornecedor
                        .computeIfAbsent(rs.getInt("fornecedor_id"), id -> new ArrayList<>()).add(leitor.ler(rs)),
                Date.valueOf(inicio), Date.valueOf(fim));
        return porFornecedor;
    }
}
