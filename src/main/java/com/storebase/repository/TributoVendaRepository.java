package com.storebase.repository;

import com.storebase.model.PainelTributos;
import com.storebase.model.ResultadoImposto;
import com.storebase.model.SimulacaoTributos;
import com.storebase.model.Tributo;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.Date;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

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
                rs.getBigDecimal("valor_total_tributos"),
                rs.getBigDecimal("valor_icms_st"), rs.getBigDecimal("valor_somado"), lerTributos(rs.getString("somados")));
        // A base e o valor do item mais o IS: tirando o IS, sobra o valor do item com o desconto.
        return new SimulacaoTributos.Item(rs.getInt("produto_id"), rs.getString("nome"), rs.getString("ncm"),
                rs.getString("cst_ibs_cbs"), rs.getString("c_class_trib"), rs.getString("cfop"),
                rs.getString("cst"), null, base.subtract(is), tributos);
    };

    private static Set<Tributo> lerTributos(String texto) {
        return Arrays.stream(texto.split(",")).filter(nome -> !nome.isEmpty()).map(Tributo::valueOf)
                .collect(Collectors.toUnmodifiableSet());
    }

    /** Roda na transacao da venda: se falhar, a venda inteira e desfeita (D17). */
    public void inserir(int vendaId, SimulacaoTributos.Item item) {
        ResultadoImposto t = item.tributos();
        jdbcTemplate.update("INSERT INTO item_pedido_imposto (pedido_id, produto_id, ncm, cst_ibs_cbs, c_class_trib, "
                        + "aliq_cbs, aliq_ibs_uf, aliq_ibs_mun, aliq_is, base_calculo, valor_cbs, valor_ibs_uf, "
                        + "valor_ibs_mun, valor_is, valor_icms, valor_ipi, valor_total_tributos, "
                        + "valor_icms_st, valor_somado, somados) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                vendaId, item.produtoId(), item.ncm(), item.cstIbsCbs(), item.cClassTrib(),
                t.aliqCbs(), t.aliqIbsUf(), t.aliqIbsMun(), t.aliqIs(), t.baseCalculo(), t.valorCbs(), t.valorIbsUf(),
                t.valorIbsMun(), t.valorIs(), t.valorIcms(), t.valorIpi(), t.totalTributos(),
                t.valorIcmsSt(), t.valorSomado(),
                t.somados().stream().sorted().map(Tributo::name).collect(Collectors.joining(",")));
    }

    public List<SimulacaoTributos.Item> listarPorVenda(int vendaId) {
        return jdbcTemplate.query("SELECT t.*, p.nome, i.cfop, i.cst FROM item_pedido_imposto t "
                + "JOIN item_pedido i ON i.pedido_id = t.pedido_id AND i.produto_id = t.produto_id "
                + "JOIN produto p ON p.id = t.produto_id WHERE t.pedido_id = ? ORDER BY t.produto_id", MAPPER, vendaId);
    }

    public PainelTributos somarPeriodo(LocalDate dataInicio, LocalDate dataFim) {
        // Itens e descontos sao somados em separado: juntos, o desconto se repetiria a cada item.
        String sql = "WITH vendas AS (SELECT id, desconto FROM pedido WHERE cancelada_em IS NULL "
                + "AND DATE(data) BETWEEN ? AND ?) "
                + "SELECT (SELECT COALESCE(SUM(i.quantidade * i.preco_unitario), 0) FROM item_pedido i "
                + "JOIN vendas v ON v.id = i.pedido_id) - (SELECT COALESCE(SUM(desconto), 0) FROM vendas) AS receita, "
                + "COALESCE(SUM(t.base_calculo - t.valor_is), 0) AS receita_com_tributo, "
                + "COALESCE(SUM(t.valor_cbs), 0) AS cbs, COALESCE(SUM(t.valor_ibs_uf), 0) AS ibs_uf, "
                + "COALESCE(SUM(t.valor_ibs_mun), 0) AS ibs_mun, COALESCE(SUM(t.valor_is), 0) AS imposto_seletivo, "
                + "COALESCE(SUM(t.valor_icms), 0) AS icms, COALESCE(SUM(t.valor_ipi), 0) AS ipi, "
                + "COALESCE(SUM(t.valor_icms_st), 0) AS icms_st, COALESCE(SUM(t.valor_somado), 0) AS somado "
                + "FROM item_pedido_imposto t JOIN vendas v ON v.id = t.pedido_id";
        return jdbcTemplate.queryForObject(sql, (rs, rowNum) -> {
            BigDecimal cbs = rs.getBigDecimal("cbs");
            BigDecimal ibsUf = rs.getBigDecimal("ibs_uf");
            BigDecimal ibsMun = rs.getBigDecimal("ibs_mun");
            BigDecimal is = rs.getBigDecimal("imposto_seletivo");
            BigDecimal icms = rs.getBigDecimal("icms");
            BigDecimal ipi = rs.getBigDecimal("ipi");
            BigDecimal icmsSt = rs.getBigDecimal("icms_st");
            return new PainelTributos(rs.getBigDecimal("receita"), rs.getBigDecimal("receita_com_tributo"),
                    cbs, ibsUf, ibsMun, is, icms, icmsSt, ipi, cbs.add(ibsUf).add(ibsMun).add(is),
                    icms.add(icmsSt).add(ipi), rs.getBigDecimal("somado"));
        }, Date.valueOf(dataInicio), Date.valueOf(dataFim));
    }
}
