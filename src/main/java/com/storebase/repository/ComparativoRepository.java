package com.storebase.repository;

import com.storebase.model.Comparativo.Linha;
import com.storebase.model.Empresa;
import com.storebase.model.Loja;
import com.storebase.util.Dinheiro;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.Date;
import java.time.LocalDate;

/** Consulta a empresa do contexto atual: quem chama troca o contexto a cada empresa. */
@Repository
public class ComparativoRepository {

    private static final String DO_PERIODO = "v.cancelada_em IS NULL AND v.loja_id = ? AND DATE(v.data) BETWEEN ? AND ?";

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private record Vendas(int quantidade, BigDecimal faturamento, BigDecimal desconto, BigDecimal devolvido) {
    }

    private record Estoque(int unidades, BigDecimal valor, int abaixoDoMinimo) {
    }

    public Linha montar(Empresa empresa, Loja loja, LocalDate inicio, LocalDate fim) {
        Object[] periodo = {loja.id(), Date.valueOf(inicio), Date.valueOf(fim)};
        Vendas vendas = jdbcTemplate.queryForObject("SELECT COUNT(*) AS quantidade, "
                        + "COALESCE(SUM(v.valor_total - v.valor_devolvido), 0) AS faturamento, "
                        + "COALESCE(SUM(v.desconto), 0) AS desconto, COALESCE(SUM(v.valor_devolvido), 0) AS devolvido "
                        + "FROM pedido v WHERE " + DO_PERIODO,
                (rs, rowNum) -> new Vendas(rs.getInt("quantidade"), Dinheiro.ler(rs, "faturamento"),
                        Dinheiro.ler(rs, "desconto"), Dinheiro.ler(rs, "devolvido")), periodo);
        Integer itens = jdbcTemplate.queryForObject("SELECT COALESCE(SUM(i.quantidade - i.quantidade_devolvida), 0) "
                + "FROM item_pedido i JOIN pedido v ON i.pedido_id = v.id WHERE " + DO_PERIODO, Integer.class, periodo);
        Estoque estoque = jdbcTemplate.queryForObject("SELECT COALESCE(SUM(quantidade), 0) AS unidades, "
                        + "COALESCE(SUM(quantidade * custo), 0) AS valor, "
                        + "COUNT(*) FILTER (WHERE quantidade < minimo) AS abaixo FROM (SELECT p.custo, "
                        + EstoqueSql.naLoja("p", loja.id()) + " AS quantidade, "
                        + EstoqueSql.minimoNaLoja("p", loja.id()) + " AS minimo "
                        + "FROM produto p WHERE p.ativo AND NOT p.kit) estoque",
                (rs, rowNum) -> new Estoque(rs.getInt("unidades"), Dinheiro.ler(rs, "valor"), rs.getInt("abaixo")));
        return new Linha(empresa.id(), empresa.nome(), loja.id(), loja.nome(), loja.ativa(), vendas.quantidade(),
                vendas.faturamento(), vendas.desconto(), vendas.devolvido(), itens, estoque.unidades(),
                estoque.valor(), estoque.abaixoDoMinimo());
    }
}
