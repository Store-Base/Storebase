package com.storebase.repository;

import com.storebase.util.Quantidade;
import com.storebase.model.Comparativo.Linha;
import com.storebase.model.Empresa;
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

    private static final String DO_PERIODO = "v.cancelada_em IS NULL AND DATE(v.data) BETWEEN ? AND ?";

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private record Vendas(int quantidade, BigDecimal faturamento, BigDecimal desconto, BigDecimal devolvido) {
    }

    private record Estoque(BigDecimal unidades, BigDecimal valor, int abaixoDoMinimo) {
    }

    public Linha montar(Empresa empresa, LocalDate inicio, LocalDate fim) {
        Object[] periodo = {Date.valueOf(inicio), Date.valueOf(fim)};
        Vendas vendas = jdbcTemplate.queryForObject("SELECT COUNT(*) AS quantidade, "
                        + "COALESCE(SUM(v.valor_total - v.valor_devolvido), 0) AS faturamento, "
                        + "COALESCE(SUM(v.desconto), 0) AS desconto, COALESCE(SUM(v.valor_devolvido), 0) AS devolvido "
                        + "FROM pedido v WHERE " + DO_PERIODO,
                (rs, rowNum) -> new Vendas(rs.getInt("quantidade"), Dinheiro.ler(rs, "faturamento"),
                        Dinheiro.ler(rs, "desconto"), Dinheiro.ler(rs, "devolvido")), periodo);
        BigDecimal itens = jdbcTemplate.queryForObject("SELECT COALESCE(SUM(i.quantidade - i.quantidade_devolvida), 0) "
                + "FROM item_pedido i JOIN pedido v ON i.pedido_id = v.id WHERE " + DO_PERIODO, BigDecimal.class, periodo);
        Estoque estoque = jdbcTemplate.queryForObject("SELECT COALESCE(SUM(quantidade), 0) AS unidades, "
                        + "COALESCE(SUM(quantidade * custo), 0) AS valor, "
                        + "COUNT(*) FILTER (WHERE quantidade < minimo) AS abaixo FROM (SELECT p.custo, "
                        + "p.quantidade_estoque AS quantidade, p.estoque_minimo AS minimo "
                        + "FROM produto p WHERE p.ativo AND NOT p.kit) estoque",
                (rs, rowNum) -> new Estoque(Quantidade.ler(rs, "unidades"), Dinheiro.ler(rs, "valor"), rs.getInt("abaixo")));
        return new Linha(empresa.id(), empresa.nome(), vendas.quantidade(),
                vendas.faturamento(), vendas.desconto(), vendas.devolvido(), Quantidade.normalizar(itens), estoque.unidades(),
                estoque.valor(), estoque.abaixoDoMinimo());
    }
}
