package com.storebase.repository;

import com.storebase.util.Dinheiro;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Date;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Os documentos do mes que vao para o arquivo do SPED. */
@Repository
public class SpedRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    /**
     * @param entradaId preenchido na nota de um fornecedor; nulo na emitida pela empresa
     * @param data      emissao da propria, ou o dia em que a mercadoria entrou
     */
    public record Documento(String chave, String xml, boolean cancelada, LocalDate data, Integer entradaId) {
    }

    public record Produto(String codigo, String nome, String ncm, String barras, String cest, String unidade) {
    }

    public List<Documento> documentos(LocalDate inicio, LocalDate fim) {
        String proprias = "SELECT chave, xml, cancelada_em IS NOT NULL AS cancelada, emitida_em::date AS data, "
                + "NULL::int AS entrada_id, emitida_em AS momento FROM ";
        String periodo = " WHERE emitida_em >= ? AND emitida_em < ?";
        Date de = Date.valueOf(inicio);
        Date ate = Date.valueOf(fim.plusDays(1));
        return jdbcTemplate.query("SELECT * FROM (" + proprias + "nfce" + periodo + " UNION ALL " + proprias + "nfe"
                        + periodo + " UNION ALL SELECT chave_acesso, xml, FALSE, data_entrada::date, id, data_entrada "
                        + "FROM entrada_nota WHERE xml IS NOT NULL AND data_entrada >= ? AND data_entrada < ?) d "
                        + "ORDER BY momento, chave",
                (rs, rowNum) -> new Documento(rs.getString("chave"), rs.getString("xml"), rs.getBoolean("cancelada"),
                        rs.getDate("data").toLocalDate(), rs.getObject("entrada_id", Integer.class)),
                de, ate, de, ate, de, ate);
    }

    /** Pelo codigo que a empresa usa nas notas que emite. */
    public Map<String, Produto> produtos() {
        Map<String, Produto> produtos = new HashMap<>();
        jdbcTemplate.query("SELECT codigo, nome, ncm, codigo_barras, cest, unidade_tributavel FROM produto "
                + "ORDER BY id", rs -> {
            produtos.put(rs.getString("codigo"), ler(rs));
        });
        return produtos;
    }

    /** O codigo do fornecedor de cada item da entrada, ligado ao produto da empresa. */
    public Map<String, Produto> produtosDaEntrada(int entradaId) {
        Map<String, Produto> produtos = new HashMap<>();
        jdbcTemplate.query("SELECT i.codigo_fornecedor, p.codigo, p.nome, p.ncm, p.codigo_barras, p.cest, "
                + "p.unidade_tributavel FROM item_entrada_nota i JOIN produto p ON p.id = i.produto_id "
                + "WHERE i.entrada_id = ?", rs -> {
            produtos.put(rs.getString("codigo_fornecedor"), ler(rs));
        }, entradaId);
        return produtos;
    }

    private static Produto ler(java.sql.ResultSet rs) throws java.sql.SQLException {
        return new Produto(rs.getString("codigo"), rs.getString("nome"), rs.getString("ncm"),
                rs.getString("codigo_barras"), rs.getString("cest"), rs.getString("unidade_tributavel"));
    }

    public int vendasSemNota(LocalDate inicio, LocalDate fim) {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM pedido p WHERE p.cancelada_em IS NULL "
                        + "AND p.data >= ? AND p.data < ? AND NOT EXISTS (SELECT 1 FROM nfce n WHERE n.venda_id = p.id "
                        + "AND n.cancelada_em IS NULL) AND NOT EXISTS (SELECT 1 FROM nfe e WHERE e.venda_id = p.id "
                        + "AND e.tipo = 'VENDA' AND e.cancelada_em IS NULL)", Integer.class,
                Date.valueOf(inicio), Date.valueOf(fim.plusDays(1)));
    }

    public int entradasSemXml(LocalDate inicio, LocalDate fim) {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM entrada_nota WHERE xml IS NULL "
                        + "AND data_entrada >= ? AND data_entrada < ?", Integer.class,
                Date.valueOf(inicio), Date.valueOf(fim.plusDays(1)));
    }
}
