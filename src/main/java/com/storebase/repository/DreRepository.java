package com.storebase.repository;

import com.storebase.model.PlanoContas.Lancamento;
import com.storebase.model.Simulador.BaseSimulacao;
import com.storebase.util.Dinheiro;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Date;
import java.time.LocalDate;
import java.util.List;

/**
 * Tudo o que entra no DRE, uma linha por valor. O lancamento sem tipo gravado (os de antes do plano de contas) entra
 * no tipo automatico de hoje. Venda cancelada e conta cancelada ficam fora.
 */
@Repository
public class DreRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private static final String TIPO_VENDA = "COALESCE(p.plano_conta_id, f.plano_conta_id, "
            + "CASE WHEN f.a_prazo THEN c.venda_prazo ELSE c.venda_vista END)";
    private static final String JUNTA_FORMA = "LEFT JOIN forma_pagamento f ON f.codigo = p.forma_pagamento "
            + "CROSS JOIN configuracao_plano c ";

    private static final String TIPO_RECEBER = "COALESCE(r.plano_conta_id, CASE WHEN EXISTS (SELECT 1 FROM "
            + "ordem_servico o WHERE o.conta_receber_id = r.id) OR EXISTS (SELECT 1 FROM nfse s "
            + "WHERE s.conta_receber_id = r.id) THEN c.servico ELSE c.conta_receber END)";

    private static final String TIPO_PAGAR = "COALESCE(g.plano_conta_id, "
            + "CASE WHEN g.entrada_id IS NOT NULL THEN c.compra_mercadoria ELSE c.conta_pagar END)";

    /** Custo de uma unidade do item: o gravado na venda ou, nas antigas, o atual (no kit, o das pecas). */
    private static final String CUSTO = "COALESCE(i.custo_unitario, (SELECT SUM(k.quantidade * pk.custo) FROM "
            + "item_pedido_componente k JOIN produto pk ON pk.id = k.produto_id "
            + "WHERE k.pedido_id = i.pedido_id AND k.kit_id = i.produto_id), pr.custo)";

    private static final String VENDAS = "SELECT p.data::date AS data, " + TIPO_VENDA + " AS conta_id, "
            + "p.valor_total AS valor, 'VENDA' AS origem, p.id AS documento_id, 'Pedido de venda ' || lpad(p.id::text, 6, '0') "
            + "AS descricao FROM pedido p " + JUNTA_FORMA + "WHERE p.cancelada_em IS NULL ";

    private static final String DEVOLUCOES = "SELECT d.data::date, COALESCE(d.plano_conta_id, c.devolucao), "
            + "d.valor_dinheiro + d.valor_credito + d.valor_abatido, 'DEVOLUCAO', d.id, "
            + "'Devolução do pedido de venda ' || lpad(d.pedido_id::text, 6, '0') "
            + "FROM devolucao d CROSS JOIN configuracao_plano c ";

    private static final String CUSTO_VENDIDO = "SELECT p.data::date, c.custo_vendido, SUM(i.quantidade * " + CUSTO
            + "), 'VENDA', p.id, 'Custo do pedido de venda ' || lpad(p.id::text, 6, '0') FROM pedido p "
            + "JOIN item_pedido i ON i.pedido_id = p.id JOIN produto pr ON pr.id = i.produto_id "
            + "CROSS JOIN configuracao_plano c WHERE p.cancelada_em IS NULL GROUP BY p.id, p.data, c.custo_vendido ";

    /** O que voltou para o estoque deixa de ser custo, no mes da devolucao. */
    private static final String CUSTO_DEVOLVIDO = "SELECT d.data::date, c.custo_vendido, -SUM(v.quantidade * " + CUSTO
            + "), 'DEVOLUCAO', d.id, 'Custo que voltou ao estoque, venda ' || lpad(d.pedido_id::text, 6, '0') "
            + "FROM devolucao d JOIN item_devolucao v ON v.devolucao_id = d.id AND v.voltou_estoque "
            + "JOIN item_pedido i ON i.pedido_id = d.pedido_id AND i.produto_id = v.produto_id "
            + "JOIN produto pr ON pr.id = i.produto_id CROSS JOIN configuracao_plano c "
            + "GROUP BY d.id, d.data, d.pedido_id, c.custo_vendido ";

    private static final String RECEBER_AVULSAS = "SELECT COALESCE(r.competencia, r.emissao), " + TIPO_RECEBER
            + ", r.valor, 'RECEBER', r.id, r.descricao FROM conta_receber r CROSS JOIN configuracao_plano c "
            + "WHERE r.pedido_id IS NULL AND r.cancelada_em IS NULL ";

    private static final String PAGAR = "SELECT COALESCE(g.competencia, g.vencimento), " + TIPO_PAGAR
            + ", g.valor, 'PAGAR', g.id, g.descricao FROM conta_pagar g CROSS JOIN configuracao_plano c "
            + "WHERE g.cancelada_em IS NULL AND g.entrada_id IS NULL AND NOT g.fatura_cartao AND " + TIPO_PAGAR
            + " <> c.compra_mercadoria ";

    private static final String COMPRAS = "SELECT COALESCE(g.competencia, g.vencimento), " + TIPO_PAGAR
            + " AS conta_id, g.valor, 'PAGAR', g.id, g.descricao FROM conta_pagar g CROSS JOIN configuracao_plano c "
            + "WHERE g.cancelada_em IS NULL AND NOT g.fatura_cartao AND (g.entrada_id IS NOT NULL OR " + TIPO_PAGAR
            + " = c.compra_mercadoria) UNION ALL " + compraNoCartao("=");

    /** A compra no cartao da empresa conta na data dela; a fatura, que so a paga, fica fora. */
    private static String compraNoCartao(String comparacao) {
        String tipo = "COALESCE(k.plano_conta_id, c.conta_pagar)";
        return "SELECT k.data, " + tipo + ", k.valor, 'CARTAO', k.id, k.descricao FROM compra_cartao k "
                + "CROSS JOIN configuracao_plano c WHERE k.cancelada_em IS NULL AND " + tipo + " " + comparacao
                + " c.compra_mercadoria ";
    }

    /** Lancado direto no banco, como tarifa ou rendimento. Sem tipo, entra em outras receitas ou despesas. */
    private static final String BANCO = "SELECT m.data, COALESCE(m.plano_conta_id, CASE WHEN m.valor > 0 "
            + "THEN c.conta_receber ELSE c.conta_pagar END), ABS(m.valor), 'BANCO', m.id::int, m.descricao "
            + "FROM movimento_bancario m CROSS JOIN configuracao_plano c "
            + "WHERE m.tipo = 'LANCAMENTO' AND m.cancelado_em IS NULL ";

    private static String taxaDeCartao(String data) {
        return "SELECT t." + data + ", COALESCE(c.taxa_cartao, c.conta_pagar), t.valor_taxa, 'MAQUININHA', t.id::int, "
                + "t.descricao FROM recebivel_cartao t CROSS JOIN configuracao_plano c WHERE t.cancelado_em IS NULL "
                + "AND t.valor_taxa <> 0 ";
    }

    /** Juros e descontos das baixas, na data da baixa. */
    private static String ajuste(String tabela, String coluna, String campo, String tipo) {
        return "SELECT b.data::date, c." + tipo + ", b." + campo + ", '" + tabela + "', x.id, x.descricao "
                + "FROM baixa b JOIN " + coluna + " x ON x.id = b." + coluna + "_id CROSS JOIN configuracao_plano c "
                + "WHERE b.estornada_em IS NULL AND x.cancelada_em IS NULL AND b." + campo + " > 0 ";
    }

    private static final String AJUSTES = String.join("UNION ALL ",
            ajuste("RECEBER", "conta_receber", "juros", "juros_recebidos"),
            ajuste("RECEBER", "conta_receber", "desconto", "desconto_concedido"),
            ajuste("PAGAR", "conta_pagar", "juros", "juros_pagos"),
            ajuste("PAGAR", "conta_pagar", "desconto", "desconto_obtido"));

    /** Perda de estoque pelo custo. Nao mexe no caixa: a compra ja foi paga. */
    private static final String PERDAS = "SELECT x.data::date, c.perdas, x.valor, 'PERDA', x.id, "
            + "'Perda nº ' || x.id || ', ' || pr.nome FROM perda x JOIN produto pr ON pr.id = x.produto_id "
            + "CROSS JOIN configuracao_plano c WHERE x.estornada_em IS NULL AND x.valor > 0 ";

    private static final String POR_FATURAMENTO = String.join("UNION ALL ", VENDAS, DEVOLUCOES, CUSTO_VENDIDO,
            CUSTO_DEVOLVIDO, RECEBER_AVULSAS, PAGAR, AJUSTES, compraNoCartao("<>"), BANCO,
            taxaDeCartao("data_venda"), PERDAS);

    /** Recebimentos: a venda com conta entra pela baixa; a avulsa, que nao tem conta, pela propria venda. */
    private static final String RECEBIDO = "SELECT b.data::date, CASE WHEN r.pedido_id IS NULL THEN " + TIPO_RECEBER
            + " ELSE " + TIPO_VENDA + " END, b.valor, 'RECEBER', r.id, r.descricao FROM baixa b "
            + "JOIN conta_receber r ON r.id = b.conta_receber_id LEFT JOIN pedido p ON p.id = r.pedido_id "
            + JUNTA_FORMA + "WHERE b.estornada_em IS NULL AND r.cancelada_em IS NULL AND b.nfse_id IS NULL ";

    private static final String AVULSAS = "SELECT p.data::date, " + TIPO_VENDA + ", p.valor_total - p.credito_usado, "
            + "'VENDA', p.id, 'Pedido de venda ' || lpad(p.id::text, 6, '0') FROM pedido p " + JUNTA_FORMA
            + "WHERE p.cancelada_em IS NULL AND NOT EXISTS (SELECT 1 FROM conta_receber r WHERE r.pedido_id = p.id) ";

    private static final String DEVOLVIDO = "SELECT d.data::date, COALESCE(d.plano_conta_id, c.devolucao), "
            + "d.valor_dinheiro, 'DEVOLUCAO', d.id, 'Devolução do pedido de venda ' || lpad(d.pedido_id::text, 6, '0') "
            + "FROM devolucao d CROSS JOIN configuracao_plano c WHERE d.valor_dinheiro > 0 ";

    private static final String PAGO = "SELECT b.data::date, " + TIPO_PAGAR + ", b.valor, 'PAGAR', g.id, g.descricao "
            + "FROM baixa b JOIN conta_pagar g ON g.id = b.conta_pagar_id CROSS JOIN configuracao_plano c "
            + "WHERE b.estornada_em IS NULL AND g.cancelada_em IS NULL AND b.forma_pagamento <> 'CREDITO_FORNECEDOR' "
            + "AND NOT g.fatura_cartao ";

    /** O pagamento da fatura dividido entre as compras dela, para cada uma cair no seu tipo. */
    private static final String FATURA_PAGA = "SELECT b.data::date, COALESCE(k.plano_conta_id, c.conta_pagar), "
            + "ROUND(b.valor * q.valor / g.valor, 2), 'CARTAO', k.id, k.descricao FROM baixa b "
            + "JOIN conta_pagar g ON g.id = b.conta_pagar_id AND g.fatura_cartao "
            + "JOIN parcela_cartao q ON q.conta_pagar_id = g.id JOIN compra_cartao k ON k.id = q.compra_id "
            + "CROSS JOIN configuracao_plano c WHERE b.estornada_em IS NULL AND g.cancelada_em IS NULL ";

    private static final String POR_PAGAMENTO = String.join("UNION ALL ", RECEBIDO, AVULSAS, DEVOLVIDO, PAGO, AJUSTES,
            FATURA_PAGA, BANCO, taxaDeCartao("recebido_em"));

    public List<Lancamento> listar(LocalDate inicio, LocalDate fim, boolean porPagamento) {
        return consultar(porPagamento ? POR_PAGAMENTO : POR_FATURAMENTO, inicio, fim);
    }

    /** Compras de mercadoria, que no faturamento ficam fora: o custo entra quando o produto e vendido. */
    public List<Lancamento> listarCompras(LocalDate inicio, LocalDate fim) {
        return consultar(COMPRAS, inicio, fim);
    }

    /**
     * O que os simuladores pedem, pelo faturamento: receita (vendas menos devolucoes, e as contas a receber
     * avulsas), custo do que foi vendido, outras despesas e em quantos meses houve venda.
     */
    public BaseSimulacao somarParaSimulacao(LocalDate inicio, LocalDate fim) {
        String sql = "SELECT COALESCE(SUM(CASE origem WHEN 'V' THEN valor WHEN 'D' THEN -valor END), 0) AS receita, "
                + "COALESCE(SUM(valor) FILTER (WHERE origem = 'A'), 0) AS avulsas, "
                + "COALESCE(SUM(valor) FILTER (WHERE origem = 'C'), 0) AS custo, "
                + "COALESCE(SUM(valor) FILTER (WHERE origem = 'P'), 0) AS despesas, "
                + "COUNT(DISTINCT date_trunc('month', data)) FILTER (WHERE origem = 'V') AS meses FROM ("
                + marcar(VENDAS, "V") + " UNION ALL " + marcar(DEVOLUCOES, "D") + " UNION ALL "
                + marcar(RECEBER_AVULSAS, "A") + " UNION ALL " + marcar(CUSTO_VENDIDO, "C") + " UNION ALL "
                + marcar(CUSTO_DEVOLVIDO, "C") + " UNION ALL " + marcar(PAGAR, "P") + " UNION ALL "
                + marcar(compraNoCartao("<>"), "P") + " UNION ALL "
                + marcar(PERDAS, "P") + ") t WHERE data BETWEEN ? AND ?";
        return jdbcTemplate.queryForObject(sql, (rs, rowNum) -> new BaseSimulacao(
                Dinheiro.ler(rs, "receita"), Dinheiro.ler(rs, "avulsas"), Dinheiro.ler(rs, "custo"),
                Dinheiro.ler(rs, "despesas"), rs.getInt("meses")), Date.valueOf(inicio), Date.valueOf(fim));
    }

    private static String marcar(String consulta, String marca) {
        return "SELECT data, valor, '" + marca + "' AS origem FROM (" + consulta
                + ") AS q(data, conta_id, valor, tipo, documento_id, descricao)";
    }

    private List<Lancamento> consultar(String sql, LocalDate inicio, LocalDate fim) {
        return jdbcTemplate.query("SELECT * FROM (" + sql + ") AS l(data, conta_id, valor, origem, documento_id, "
                + "descricao) WHERE data BETWEEN ? AND ? ORDER BY data, documento_id", (rs, rowNum) -> new Lancamento(
                rs.getDate("data").toLocalDate(), rs.getInt("conta_id"), Dinheiro.ler(rs, "valor"),
                rs.getString("origem"), rs.getInt("documento_id"), rs.getString("descricao")),
                Date.valueOf(inicio), Date.valueOf(fim));
    }
}
