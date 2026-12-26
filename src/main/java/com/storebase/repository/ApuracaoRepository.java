package com.storebase.repository;

import com.storebase.model.Apuracao;
import com.storebase.util.Dinheiro;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.Date;
import java.time.LocalDate;
import java.util.List;

/**
 * De onde vem cada valor da apuracao: os impostos gravados em cada item vendido, as entradas por nota, as
 * devolucoes, o DIFAL das notas emitidas, o ISS das notas de servico e os ajustes.
 */
@Repository
public class ApuracaoRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    /** Quanto da venda devolvida cada item representa. */
    private static final String DEVOLVIDOS = "FROM item_devolucao v JOIN devolucao d ON d.id = v.devolucao_id "
            + "JOIN pedido p ON p.id = d.pedido_id "
            + "JOIN item_pedido i ON i.pedido_id = d.pedido_id AND i.produto_id = v.produto_id "
            + "JOIN item_pedido_imposto t ON t.pedido_id = d.pedido_id AND t.produto_id = v.produto_id ";

    /** A venda, com o imposto como estava no dia. CBS, IBS e IS so a partir do inicio da cobranca (o parametro). */
    private static final String VENDAS = "SELECT p.data, x.imposto, FALSE, 'Vendas', x.valor FROM pedido p "
            + "JOIN item_pedido_imposto t ON t.pedido_id = p.id CROSS JOIN LATERAL (VALUES ('ICMS', t.valor_icms), "
            + "('ICMS_ST', t.valor_icms_st), ('IPI', t.valor_ipi), "
            + "('CBS', CASE WHEN p.data >= CAST(? AS DATE) THEN t.valor_cbs ELSE 0 END), "
            + "('IBS', CASE WHEN p.data >= CAST(? AS DATE) THEN t.valor_ibs_uf + t.valor_ibs_mun ELSE 0 END), "
            + "('IS', CASE WHEN p.data >= CAST(? AS DATE) THEN t.valor_is ELSE 0 END)) AS x (imposto, valor) "
            + "WHERE p.cancelada_em IS NULL ";

    private static final String DEVOLUCOES = "SELECT d.data, x.imposto, FALSE, 'Devoluções de clientes', "
            + "-x.valor * v.quantidade / i.quantidade " + DEVOLVIDOS + "CROSS JOIN LATERAL (VALUES "
            + "('ICMS', t.valor_icms), ('ICMS_ST', t.valor_icms_st), ('IPI', t.valor_ipi), "
            + "('CBS', CASE WHEN p.data >= CAST(? AS DATE) THEN t.valor_cbs ELSE 0 END), "
            + "('IBS', CASE WHEN p.data >= CAST(? AS DATE) THEN t.valor_ibs_uf + t.valor_ibs_mun ELSE 0 END), "
            + "('IS', CASE WHEN p.data >= CAST(? AS DATE) THEN t.valor_is ELSE 0 END)) AS x (imposto, valor) "
            + "WHERE p.cancelada_em IS NULL ";

    private static final String ENTRADAS = "SELECT e.data_entrada, x.imposto, TRUE, 'Entradas por nota', x.valor "
            + "FROM entrada_nota e JOIN item_entrada_nota i ON i.entrada_id = e.id CROSS JOIN LATERAL (VALUES "
            + "('ICMS', i.valor_icms), ('IPI', i.valor_ipi)) AS x (imposto, valor) ";

    private static final String DEVOLVIDAS_AO_FORNECEDOR = "SELECT d.data, x.imposto, TRUE, "
            + "'Devoluções a fornecedor', -x.valor * v.quantidade / i.quantidade "
            + "FROM item_devolucao_fornecedor v JOIN devolucao_fornecedor d ON d.id = v.devolucao_id "
            + "JOIN item_entrada_nota i ON i.id = v.item_entrada_id CROSS JOIN LATERAL (VALUES "
            + "('ICMS', i.valor_icms), ('IPI', i.valor_ipi)) AS x (imposto, valor) ";

    private static final String DIFAL = "SELECT n.emitida_em, 'DIFAL', FALSE, CASE WHEN n.tipo = 'DEVOLUCAO_CLIENTE' "
            + "THEN 'Devoluções de clientes' ELSE 'Notas interestaduais' END, "
            + "(COALESCE(n.valor_difal, 0) + COALESCE(n.valor_fcp, 0)) "
            + "* CASE WHEN n.tipo = 'DEVOLUCAO_CLIENTE' THEN -1 ELSE 1 END FROM nfe n "
            + "WHERE n.cancelada_em IS NULL AND n.uf_destino IS NOT NULL AND n.tipo IN ('VENDA', 'DEVOLUCAO_CLIENTE') ";

    /** O DIFAL e o FCP das compras para uso, consumo ou ativo, no mes da entrada. */
    private static final String DIFAL_COMPRAS = "SELECT e.data_entrada, 'DIFAL', FALSE, "
            + "'Compras para uso, consumo ou ativo', c.valor_difal + c.valor_fcp FROM difal_compra c "
            + "JOIN entrada_nota e ON e.id = c.entrada_id ";

    /** O ISS retido pelo tomador e pago por ele, e nao pela empresa. */
    private static final String SERVICOS = "SELECT s.emitida_em, x.imposto, x.credito, x.origem, x.valor "
            + "FROM nfse s CROSS JOIN LATERAL (VALUES ('ISS', FALSE, 'Notas de serviço', s.valor_iss - s.ret_iss), "
            + "('RECEITA', FALSE, 'Serviços', s.valor), ('PIS', TRUE, 'Retido pelos clientes', s.ret_pis), "
            + "('COFINS', TRUE, 'Retido pelos clientes', s.ret_cofins)) AS x (imposto, credito, origem, valor) "
            + "WHERE s.cancelada_em IS NULL ";

    private static final String RECEITA_VENDAS = "SELECT p.data, 'RECEITA', FALSE, 'Vendas', p.valor_total "
            + "FROM pedido p WHERE p.cancelada_em IS NULL ";

    private static final String RECEITA_DEVOLVIDA = "SELECT d.data, 'RECEITA', FALSE, 'Devoluções', "
            + "-(d.valor_dinheiro + d.valor_credito + d.valor_abatido) FROM devolucao d ";

    private static final String AJUSTES = "SELECT a.competencia, a.imposto, a.tipo = 'CREDITO', "
            + "CASE WHEN a.origem = 'MANUAL' THEN 'Ajustes feitos à mão' ELSE 'Ajustes de ' || lower(a.origem) END, "
            + "a.valor FROM apuracao_ajuste a ";

    private static final String MOVIMENTOS = "SELECT date_trunc('month', data)::date AS competencia, imposto, "
            + "credito, origem, ROUND(SUM(valor), 2) AS valor FROM (" + String.join(" UNION ALL ", VENDAS, DEVOLUCOES,
            ENTRADAS, DEVOLVIDAS_AO_FORNECEDOR, DIFAL,
            DIFAL_COMPRAS, SERVICOS, RECEITA_VENDAS, RECEITA_DEVOLVIDA, AJUSTES)
            + ") AS m (data, imposto, credito, origem, valor) WHERE data < ? GROUP BY 1, 2, 3, 4 "
            + "HAVING ROUND(SUM(valor), 2) <> 0 ORDER BY 1, 2, 3, 4";

    /** Do primeiro mes com movimento ate o pedido, porque o saldo credor passa de um mes para o outro. */
    public List<Apuracao.Movimento> movimentos(LocalDate competencia, LocalDate inicioCobranca) {
        Date inicio = Date.valueOf(inicioCobranca);
        return jdbcTemplate.query(MOVIMENTOS, (rs, rowNum) -> new Apuracao.Movimento(
                rs.getDate("competencia").toLocalDate(), rs.getString("imposto"), rs.getBoolean("credito"),
                rs.getString("origem"), Dinheiro.ler(rs, "valor")),
                inicio, inicio, inicio, inicio, inicio, inicio, Date.valueOf(competencia.plusMonths(1)));
    }

    public List<Apuracao.Ajuste> ajustes(LocalDate competencia) {
        return jdbcTemplate.query("SELECT a.*, u.nome AS usuario FROM apuracao_ajuste a LEFT JOIN usuario u "
                        + "ON u.id = a.usuario_id WHERE a.competencia = ? ORDER BY a.id",
                (rs, rowNum) -> new Apuracao.Ajuste(rs.getInt("id"), rs.getDate("competencia").toLocalDate(),
                        Apuracao.Imposto.valueOf(rs.getString("imposto")), "CREDITO".equals(rs.getString("tipo")),
                        Dinheiro.ler(rs, "valor"), rs.getString("descricao"), rs.getString("origem"),
                        rs.getString("usuario")),
                Date.valueOf(competencia));
    }

    public void inserirAjuste(Apuracao.NovoAjuste ajuste, int usuarioId) {
        jdbcTemplate.update("INSERT INTO apuracao_ajuste (competencia, imposto, tipo, valor, descricao, usuario_id) "
                        + "VALUES (?, ?, ?, ?, ?, ?)", Date.valueOf(ajuste.competencia()), ajuste.imposto().name(),
                ajuste.credito() ? "CREDITO" : "DEBITO", ajuste.valor(), ajuste.descricao(), usuarioId);
    }

    /** So os feitos a mao: os de outra origem mudam no documento que os gerou. */
    public int excluirAjuste(int id) {
        return jdbcTemplate.update("DELETE FROM apuracao_ajuste WHERE id = ? AND origem = 'MANUAL'", id);
    }

    public BigDecimal retido(String coluna, LocalDate competencia) {
        String nome = switch (coluna) {
            case "irrf" -> "ret_irrf";
            case "csll" -> "ret_csll";
            case "inss" -> "ret_inss";
            case "iss" -> "ret_iss";
            default -> throw new IllegalArgumentException(coluna);
        };
        return jdbcTemplate.queryForObject("SELECT COALESCE(SUM(" + nome + "), 0) FROM nfse WHERE cancelada_em IS NULL "
                        + "AND emitida_em >= ? AND emitida_em < ?", BigDecimal.class, Date.valueOf(competencia),
                Date.valueOf(competencia.plusMonths(1)));
    }
}
