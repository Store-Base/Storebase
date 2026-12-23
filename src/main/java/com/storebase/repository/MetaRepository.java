package com.storebase.repository;

import com.storebase.util.Contexto;
import com.storebase.util.Dinheiro;
import com.storebase.model.MetasDoMes.Andamento;
import com.storebase.model.MetasDoMes.DoFuncionario;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

/** O vendido e o mesmo do relatorio de vendas: sem as canceladas e sem o devolvido. */
@Repository
public class MetaRepository {

    private static final String VENDIDO = "COALESCE(SUM(p.valor_total - p.valor_devolvido), 0)";
    private static final String NO_MES = "p.cancelada_em IS NULL AND DATE(p.data) BETWEEN ? AND ?";

    @Autowired
    private JdbcTemplate jdbcTemplate;

    public Andamento daLoja(YearMonth mes) {
        return jdbcTemplate.queryForObject("SELECT (SELECT valor FROM meta_venda WHERE mes = ? AND usuario_id IS NULL) "
                        + "AS valor, (SELECT " + VENDIDO + " FROM pedido p WHERE " + NO_MES + ") AS vendido",
                (rs, rowNum) -> new Andamento(valor(rs), Dinheiro.ler(rs, "vendido")),
                mes.atDay(1), mes.atDay(1), mes.atEndOfMonth());
    }

    /** Quem entra na empresa atual, ou ja tem meta ou venda no mes. Os vendedores primeiro. */
    public List<DoFuncionario> dosFuncionarios(YearMonth mes) {
        LocalDate inicio = mes.atDay(1);
        return jdbcTemplate.query("SELECT u.id, u.nome, u.cargo, u.ativo, m.valor, COALESCE(v.vendido, 0) AS vendido "
                        + "FROM usuario u LEFT JOIN meta_venda m ON m.usuario_id = u.id AND m.mes = ? "
                        + "LEFT JOIN (SELECT p.usuario_id, " + VENDIDO + " AS vendido FROM pedido p WHERE " + NO_MES
                        + " GROUP BY p.usuario_id) v ON v.usuario_id = u.id "
                        + "WHERE u.ativo AND " + entraNaEmpresa("u") + " OR m.valor IS NOT NULL OR v.vendido IS NOT NULL "
                        + "ORDER BY u.cargo <> 'VENDEDOR', u.nome, u.id",
                (rs, rowNum) -> new DoFuncionario(rs.getInt("id"), rs.getString("nome"), rs.getString("cargo"),
                        rs.getBoolean("ativo"), valor(rs), Dinheiro.ler(rs, "vendido")),
                inicio, inicio, mes.atEndOfMonth());
    }

    /** A mesma regra do Funcionario.entraNa, em SQL. A empresa e um int: entra direto. */
    static String entraNaEmpresa(String usuario) {
        return "(" + usuario + ".cargo = 'ADMINISTRADOR' OR ',' || COALESCE(" + usuario + ".empresas, '1') || ',' LIKE '%,"
                + Contexto.empresa() + ",%')";
    }

    public Andamento doFuncionario(YearMonth mes, int funcionarioId) {
        return jdbcTemplate.queryForObject("SELECT (SELECT valor FROM meta_venda WHERE mes = ? AND usuario_id = ?) "
                        + "AS valor, (SELECT " + VENDIDO + " FROM pedido p WHERE " + NO_MES + " AND p.usuario_id = ?) AS vendido",
                (rs, rowNum) -> new Andamento(valor(rs), Dinheiro.ler(rs, "vendido")),
                mes.atDay(1), funcionarioId, mes.atDay(1), mes.atEndOfMonth(), funcionarioId);
    }

    /** @param funcionarioId nulo para a meta da loja */
    public void salvar(YearMonth mes, Integer funcionarioId, BigDecimal valor) {
        jdbcTemplate.update("INSERT INTO meta_venda (mes, usuario_id, valor) VALUES (?, ?, ?) "
                        + "ON CONFLICT (mes, COALESCE(usuario_id, 0)) DO UPDATE SET valor = EXCLUDED.valor",
                new Object[]{mes.atDay(1), funcionarioId, valor}, new int[]{Types.DATE, Types.INTEGER, Types.NUMERIC});
    }

    public void excluir(YearMonth mes, Integer funcionarioId) {
        jdbcTemplate.update("DELETE FROM meta_venda WHERE mes = ? AND COALESCE(usuario_id, 0) = ?",
                mes.atDay(1), funcionarioId == null ? 0 : funcionarioId);
    }

    private static BigDecimal valor(ResultSet rs) throws SQLException {
        return rs.getBigDecimal("valor");
    }
}
