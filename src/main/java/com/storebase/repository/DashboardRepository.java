package com.storebase.repository;

import com.storebase.util.Quantidade;
import com.storebase.util.Dinheiro;
import java.math.BigDecimal;
import com.storebase.model.SituacaoEstoque;
import com.storebase.model.VendasPeriodo;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Repository
public class DashboardRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    /** O vencido segue gravado como aberto, mas nao pode mais virar venda. Vence no dia data + validade. */
    private static final String ORCAMENTOS_VALIDOS =
            "SELECT COUNT(*) FROM orcamento WHERE status = 'aberto' AND CAST(data AS date) + validade_dias >= ?";
    private static final String VALOR_ORCAMENTOS_VALIDOS =
            ORCAMENTOS_VALIDOS.replace("COUNT(*)", "COALESCE(SUM(valor_total),0)");

    public Map<String, Object> getAdminStats() {
        Map<String, Object> stats = new HashMap<>();

        jdbcTemplate.query(
                "SELECT COUNT(*) AS qtd, COALESCE(SUM(valor_total - valor_devolvido),0) AS total FROM pedido WHERE cancelada_em IS NULL AND DATE(data)=CURRENT_DATE",
                (RowCallbackHandler) rs -> {
                    stats.put("vendasHojeQtd", rs.getInt("qtd"));
                    stats.put("vendasHojeTotal", Dinheiro.ler(rs, "total"));
                });

        stats.put("totalClientes", jdbcTemplate.queryForObject("SELECT COUNT(*) FROM cliente", Integer.class));
        stats.put("totalFuncionarios", jdbcTemplate.queryForObject("SELECT COUNT(*) FROM usuario u WHERE "
                + MetaRepository.entraNaEmpresa("u"), Integer.class));

        Map<SituacaoEstoque, Integer> situacoes = contarPorSituacao();
        int criticos = situacoes.get(SituacaoEstoque.CRITICO);
        int baixos = situacoes.get(SituacaoEstoque.BAIXO);
        stats.put("alertasCriticos", criticos);
        stats.put("alertasBaixos", baixos);
        stats.put("alertasEstoque", criticos + baixos);

        stats.put("orcamentosAbertos",
                jdbcTemplate.queryForObject(ORCAMENTOS_VALIDOS, Integer.class, LocalDate.now()));
        stats.put("valorOrcamentosAbertos",
                jdbcTemplate.queryForObject(VALOR_ORCAMENTOS_VALIDOS, BigDecimal.class, LocalDate.now()));
        stats.put("totalVendasMes",
                jdbcTemplate.queryForObject("SELECT COALESCE(SUM(valor_total - valor_devolvido),0) FROM pedido WHERE cancelada_em IS NULL", BigDecimal.class));

        return stats;
    }

    /** De onde vem o valor em estoque: quantidade vezes custo de cada produto. */
    public List<Map<String, Object>> getValorDoEstoque() {
        return jdbcTemplate.query("SELECT nome, codigo, estoque_disponivel, custo FROM " + EstoqueSql.produtos()
                        + " WHERE ativo = true AND NOT kit AND estoque_disponivel <> 0 "
                        + "ORDER BY estoque_disponivel * custo DESC, nome",
                (rs, rowNum) -> Map.<String, Object>of("nome", rs.getString("nome"), "codigo", rs.getString("codigo"),
                        "quantidade", Quantidade.ler(rs, "estoque_disponivel"), "custo", Dinheiro.ler(rs, "custo"),
                        "total", Dinheiro.vezes(Dinheiro.ler(rs, "custo"), Quantidade.ler(rs, "estoque_disponivel"))));
    }

    /** @param funcionarioId nulo para as vendas de todos */
    public List<VendasPeriodo.Dia> getVendasPorDia(LocalDate inicio, LocalDate fim, Integer funcionarioId) {
        return jdbcTemplate.query("SELECT DATE(data) AS dia, COUNT(*) AS quantidade, "
                        + "SUM(valor_total - valor_devolvido) AS total FROM pedido WHERE cancelada_em IS NULL "
                        + "AND DATE(data) BETWEEN ? AND ? AND (CAST(? AS INT) IS NULL OR usuario_id = CAST(? AS INT)) "
                        + "GROUP BY DATE(data) ORDER BY 1",
                (rs, rowNum) -> new VendasPeriodo.Dia(rs.getObject("dia", LocalDate.class), rs.getInt("quantidade"),
                        Dinheiro.ler(rs, "total")), inicio, fim, funcionarioId, funcionarioId);
    }

    public List<Map<String, Object>> getUltimasVendas(int limit) {
        String sql = "SELECT p.id, p.valor_total - p.valor_devolvido AS valor_total, p.forma_pagamento, p.data, " +
                     "COALESCE(c.nome,'Avulso') AS cliente_nome, u.nome AS func_nome " +
                     "FROM pedido p LEFT JOIN cliente c ON p.cliente_id=c.id " +
                     "JOIN usuario u ON p.usuario_id=u.id WHERE p.cancelada_em IS NULL ORDER BY p.data DESC LIMIT ?";
        return jdbcTemplate.query(sql, DashboardRepository::mapVendaResumo, limit);
    }

    public Map<String, Object> getStatsVendedor(int funcId) {
        Map<String, Object> stats = new HashMap<>();

        jdbcTemplate.query(
                "SELECT COUNT(*) AS qtd, COALESCE(SUM(valor_total - valor_devolvido),0) AS total FROM pedido WHERE cancelada_em IS NULL AND DATE(data)=CURRENT_DATE AND usuario_id=?",
                (RowCallbackHandler) rs -> {
                    stats.put("vendasHojeQtd", rs.getInt("qtd"));
                    stats.put("vendasHojeTotal", Dinheiro.ler(rs, "total"));
                }, funcId);

        jdbcTemplate.query(
                "SELECT COUNT(*) AS qtd, COALESCE(SUM(valor_total - valor_devolvido),0) AS total FROM pedido WHERE cancelada_em IS NULL AND usuario_id=?",
                (RowCallbackHandler) rs -> {
                    stats.put("totalVendasQtd", rs.getInt("qtd"));
                    stats.put("totalVendasMes", Dinheiro.ler(rs, "total"));
                }, funcId);

        stats.put("totalClientes", jdbcTemplate.queryForObject("SELECT COUNT(*) FROM cliente", Integer.class));
        stats.put("meusOrcamentosAbertos", jdbcTemplate.queryForObject(
                ORCAMENTOS_VALIDOS + " AND usuario_id = ?", Integer.class, LocalDate.now(), funcId));

        return stats;
    }

    public List<Map<String, Object>> getMinhasVendas(int funcId, int limit) {
        String sql = "SELECT p.id, p.valor_total - p.valor_devolvido AS valor_total, p.forma_pagamento, p.data, " +
                     "COALESCE(c.nome,'Avulso') AS cliente_nome, u.nome AS func_nome " +
                     "FROM pedido p LEFT JOIN cliente c ON p.cliente_id=c.id " +
                     "JOIN usuario u ON p.usuario_id=u.id WHERE p.cancelada_em IS NULL AND p.usuario_id=? " +
                     "ORDER BY p.data DESC LIMIT ?";
        return jdbcTemplate.query(sql, DashboardRepository::mapVendaResumo, funcId, limit);
    }

    public Map<String, Object> getStatsEstoque() {
        Map<String, Object> stats = new HashMap<>();

        jdbcTemplate.query(
                "SELECT COUNT(*) AS total, COALESCE(SUM(estoque_disponivel*custo),0) AS valor_total " +
                "FROM " + EstoqueSql.produtos() + " WHERE ativo = true AND NOT kit AND NOT fora_de_linha",
                (RowCallbackHandler) rs -> {
                    stats.put("totalProdutos", rs.getInt("total"));
                    stats.put("valorTotalEstoque", Dinheiro.ler(rs, "valor_total"));
                });

        Map<SituacaoEstoque, Integer> situacoes = contarPorSituacao();
        stats.put("produtosCriticos", situacoes.get(SituacaoEstoque.CRITICO));
        stats.put("produtosBaixos", situacoes.get(SituacaoEstoque.BAIXO));
        stats.put("produtosOK", situacoes.get(SituacaoEstoque.OK));

        List<Map<String, Object>> alertas = jdbcTemplate.query(
                "SELECT id, nome, codigo, estoque_disponivel, estoque_minimo FROM " + EstoqueSql.produtos() + " " +
                "WHERE ativo = true AND NOT kit AND NOT fora_de_linha AND estoque_disponivel < estoque_minimo ORDER BY estoque_disponivel",
                (rs, rowNum) -> {
                    Map<String, Object> a = new HashMap<>();
                    a.put("produtoId", rs.getInt("id"));
                    a.put("nomeProduto", rs.getString("nome"));
                    a.put("codigo", rs.getString("codigo"));
                    BigDecimal qty = Quantidade.ler(rs, "estoque_disponivel");
                    a.put("quantidade", qty);
                    a.put("status", SituacaoEstoque.de(qty, Quantidade.ler(rs, "estoque_minimo")));
                    return a;
                });

        stats.put("alertas", alertas);
        return stats;
    }

    /** Conta os produtos ativos em cada situacao. A regra fica so na SituacaoEstoque. */
    private Map<SituacaoEstoque, Integer> contarPorSituacao() {
        Map<SituacaoEstoque, Integer> total = new EnumMap<>(SituacaoEstoque.class);
        for (SituacaoEstoque situacao : SituacaoEstoque.values()) total.put(situacao, 0);
        jdbcTemplate.query("SELECT estoque_disponivel, estoque_minimo FROM " + EstoqueSql.produtos() + " WHERE ativo = true AND NOT kit",
                (RowCallbackHandler) rs -> total.merge(
                        SituacaoEstoque.de(Quantidade.ler(rs, "estoque_disponivel"), Quantidade.ler(rs, "estoque_minimo")),
                        1, Integer::sum));
        return total;
    }

    private static Map<String, Object> mapVendaResumo(ResultSet rs, int rowNum) throws SQLException {
        Map<String, Object> v = new HashMap<>();
        v.put("id", rs.getInt("id"));
        v.put("clienteNome", rs.getString("cliente_nome"));
        v.put("funcionarioNome", rs.getString("func_nome"));
        v.put("total", Dinheiro.ler(rs, "valor_total"));
        v.put("formaPagamento", rs.getString("forma_pagamento"));
        v.put("dataHora", rs.getString("data"));
        return v;
    }
}
