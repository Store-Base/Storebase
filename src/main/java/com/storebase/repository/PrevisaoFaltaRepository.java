package com.storebase.repository;

import com.storebase.util.Quantidade;
import com.storebase.model.Analise.ConsumoProduto;
import com.storebase.util.Dinheiro;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Date;
import java.time.LocalDate;
import java.util.List;

/** O ritmo de saida de cada produto e o que se sabe do fornecedor dele. */
@Repository
public class PrevisaoFaltaRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    /** Saida e o que a venda levou, menos o que voltou, e a materia-prima usada na producao. */
    private static final String SAIDAS = "SELECT produto_id, data::date AS dia, quantidade FROM movimentacao_estoque "
            + "WHERE data::date >= ? AND (tipo IN ('VENDA', 'CANCELAMENTO', 'DEVOLUCAO') "
            + "OR (tipo = 'PRODUCAO' AND quantidade < 0))";

    private static final String ULTIMO_FORNECEDOR = "SELECT x.fornecedor_id FROM ("
            + "SELECT e.fornecedor_id, e.data_entrada AS quando FROM item_entrada_nota i "
            + "JOIN entrada_nota e ON e.id = i.entrada_id WHERE i.produto_id = p.id AND e.fornecedor_id IS NOT NULL "
            + "UNION ALL SELECT c.fornecedor_id, c.data FROM item_pedido_compra i "
            + "JOIN pedido_compra c ON c.id = i.pedido_compra_id WHERE i.produto_id = p.id AND c.status <> 'CANCELADO'"
            + ") x JOIN fornecedor a ON a.id = x.fornecedor_id WHERE a.ativo ORDER BY x.quando DESC LIMIT 1";

    /** Dias entre o pedido e a entrada da nota, na media dos pedidos ja recebidos do fornecedor. */
    private static final String PRAZO_MEDIDO = "SELECT c.fornecedor_id, "
            + "CEIL(AVG(e.data_entrada::date - c.data::date))::int AS dias FROM pedido_compra c "
            + "JOIN entrada_nota e ON e.id = c.entrada_id WHERE c.status = 'RECEBIDO' GROUP BY c.fornecedor_id";

    public List<ConsumoProduto> listar(LocalDate desde) {
        String sql = "WITH s AS (" + SAIDAS + "), consumo AS (SELECT produto_id, -SUM(quantidade) AS saidas, "
                + "COUNT(DISTINCT dia) FILTER (WHERE quantidade < 0) AS dias FROM s GROUP BY produto_id), "
                + "medido AS (" + PRAZO_MEDIDO + ") "
                + "SELECT p.id, p.nome, p.codigo, p.quantidade_estoque, p.estoque_minimo, p.custo, "
                + "COALESCE(k.saidas, 0) AS saidas, COALESCE(k.dias, 0) AS dias_com_saida, "
                + "(SELECT MIN(m.data)::date FROM movimentacao_estoque m WHERE m.produto_id = p.id) AS inicio, "
                + "f.id AS fornecedor_id, f.nome AS fornecedor, z.dias AS prazo_informado, md.dias AS prazo_medido, "
                + "(SELECT COALESCE(SUM(i.quantidade), 0) FROM item_pedido_compra i JOIN pedido_compra c "
                + "ON c.id = i.pedido_compra_id WHERE i.produto_id = p.id AND c.status = 'ABERTO') AS ja_pedido "
                + "FROM produto p LEFT JOIN consumo k ON k.produto_id = p.id "
                + "LEFT JOIN fornecedor f ON f.id = (" + ULTIMO_FORNECEDOR + ") "
                + "LEFT JOIN prazo_fornecedor z ON z.fornecedor_id = f.id "
                + "LEFT JOIN medido md ON md.fornecedor_id = f.id "
                + "WHERE p.ativo AND NOT p.kit AND NOT p.fora_de_linha ORDER BY p.nome, p.id";
        return jdbcTemplate.query(sql, (rs, rowNum) -> {
            Date inicio = rs.getDate("inicio");
            return new ConsumoProduto(rs.getInt("id"), rs.getString("nome"), rs.getString("codigo"),
                    Quantidade.ler(rs, "quantidade_estoque"), Quantidade.ler(rs, "estoque_minimo"), Dinheiro.ler(rs, "custo"),
                    Quantidade.ler(rs, "saidas"), rs.getInt("dias_com_saida"),
                    inicio == null ? null : inicio.toLocalDate(), rs.getObject("fornecedor_id", Integer.class),
                    rs.getString("fornecedor"), rs.getObject("prazo_informado", Integer.class),
                    rs.getObject("prazo_medido", Integer.class), Quantidade.ler(rs, "ja_pedido"));
        }, Date.valueOf(desde));
    }

    public boolean fornecedorExiste(int id) {
        return Boolean.TRUE.equals(jdbcTemplate.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM fornecedor WHERE id = ?)", Boolean.class, id));
    }

    public void gravarPrazo(int fornecedorId, Integer dias) {
        if (dias == null) {
            jdbcTemplate.update("DELETE FROM prazo_fornecedor WHERE fornecedor_id = ?", fornecedorId);
        } else {
            jdbcTemplate.update("INSERT INTO prazo_fornecedor (fornecedor_id, dias) VALUES (?, ?) "
                    + "ON CONFLICT (fornecedor_id) DO UPDATE SET dias = EXCLUDED.dias", fornecedorId, dias);
        }
    }
}
