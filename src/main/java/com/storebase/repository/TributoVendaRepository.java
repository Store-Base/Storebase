package com.storebase.repository;

import com.storebase.model.PainelTributos;
import com.storebase.model.ResultadoImposto;
import com.storebase.model.SimulacaoTributos;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.Date;
import java.time.LocalDate;
import java.util.List;

/** Tributos de cada item, como estavam no momento da venda (tabela item_pedido_imposto). */
@Repository
public class TributoVendaRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private static final RowMapper<SimulacaoTributos.Item> MAPPER = (rs, rowNum) -> {
        BigDecimal base = rs.getBigDecimal("base_calculo");
        BigDecimal is = rs.getBigDecimal("valor_is");
        ResultadoImposto tributos = new ResultadoImposto(base,
                rs.getBigDecimal("aliq_cbs"), rs.getBigDecimal("aliq_ibs_uf"), rs.getBigDecimal("aliq_ibs_mun"),
                rs.getBigDecimal("aliq_is"),
                rs.getBigDecimal("valor_cbs"), rs.getBigDecimal("valor_ibs_uf"), rs.getBigDecimal("valor_ibs_mun"),
                is, rs.getBigDecimal("valor_icms"), rs.getBigDecimal("valor_ipi"),
                rs.getBigDecimal("valor_total_tributos"));
        // A base e o valor do item mais o IS: tirando o IS, sobra o valor do item com o desconto.
        return new SimulacaoTributos.Item(rs.getInt("produto_id"), rs.getString("nome"), rs.getString("ncm"),
                rs.getString("cst_ibs_cbs"), rs.getString("c_class_trib"), null, null, base.subtract(is), tributos);
    };

    /** Roda na transacao da venda: se falhar, a venda inteira e desfeita (D17). */
    public void inserir(int vendaId, SimulacaoTributos.Item item) {
        ResultadoImposto t = item.tributos();
        jdbcTemplate.update("INSERT INTO item_pedido_imposto (pedido_id, produto_id, ncm, cst_ibs_cbs, c_class_trib, "
                        + "aliq_cbs, aliq_ibs_uf, aliq_ibs_mun, aliq_is, base_calculo, valor_cbs, valor_ibs_uf, "
                        + "valor_ibs_mun, valor_is, valor_icms, valor_ipi, valor_total_tributos) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                vendaId, item.produtoId(), item.ncm(), item.cstIbsCbs(), item.cClassTrib(),
                t.aliqCbs(), t.aliqIbsUf(), t.aliqIbsMun(), t.aliqIs(), t.baseCalculo(), t.valorCbs(), t.valorIbsUf(),
                t.valorIbsMun(), t.valorIs(), t.valorIcms(), t.valorIpi(), t.totalTributos());
    }

    public List<SimulacaoTributos.Item> listarPorVenda(int vendaId) {
        return jdbcTemplate.query("SELECT t.*, p.nome FROM item_pedido_imposto t "
                + "JOIN produto p ON p.id = t.produto_id WHERE t.pedido_id = ? ORDER BY t.produto_id", MAPPER, vendaId);
    }

    public PainelTributos somarPeriodo(LocalDate dataInicio, LocalDate dataFim) {
        // Itens e descontos sao somados em separado: juntos, o desconto se repetiria a cada item.
        String sql = "WITH vendas AS (SELECT id, desconto FROM pedido WHERE DATE(data) BETWEEN ? AND ?) "
                + "SELECT (SELECT COALESCE(SUM(i.quantidade * i.preco_unitario), 0) FROM item_pedido i "
                + "JOIN vendas v ON v.id = i.pedido_id) - (SELECT COALESCE(SUM(desconto), 0) FROM vendas) AS receita, "
                + "COALESCE(SUM(t.base_calculo - t.valor_is), 0) AS receita_com_tributo, "
                + "COALESCE(SUM(t.valor_cbs), 0) AS cbs, COALESCE(SUM(t.valor_ibs_uf), 0) AS ibs_uf, "
                + "COALESCE(SUM(t.valor_ibs_mun), 0) AS ibs_mun, COALESCE(SUM(t.valor_is), 0) AS imposto_seletivo, "
                + "COALESCE(SUM(t.valor_icms), 0) AS icms, COALESCE(SUM(t.valor_ipi), 0) AS ipi "
                + "FROM item_pedido_imposto t JOIN vendas v ON v.id = t.pedido_id";
        return jdbcTemplate.queryForObject(sql, (rs, rowNum) -> {
            BigDecimal cbs = rs.getBigDecimal("cbs");
            BigDecimal ibsUf = rs.getBigDecimal("ibs_uf");
            BigDecimal ibsMun = rs.getBigDecimal("ibs_mun");
            BigDecimal is = rs.getBigDecimal("imposto_seletivo");
            BigDecimal icms = rs.getBigDecimal("icms");
            BigDecimal ipi = rs.getBigDecimal("ipi");
            return new PainelTributos(rs.getBigDecimal("receita"), rs.getBigDecimal("receita_com_tributo"),
                    cbs, ibsUf, ibsMun, is, icms, ipi, cbs.add(ibsUf).add(ibsMun).add(is), icms.add(ipi));
        }, Date.valueOf(dataInicio), Date.valueOf(dataFim));
    }
}
