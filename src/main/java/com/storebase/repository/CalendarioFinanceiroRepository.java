package com.storebase.repository;

import com.storebase.model.Analise.Vencimento;
import com.storebase.util.Dinheiro;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.Date;
import java.time.LocalDate;
import java.util.List;

/** O que vence para receber e para pagar. */
@Repository
public class CalendarioFinanceiroRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private static final String RECEBER = "SELECT r.vencimento AS data, 'RECEBER' AS tipo, TRUE AS entrada, "
            + "c.nome || ': ' || r.descricao AS descricao, r.valor, r.valor - r.valor_pago AS pendente "
            + "FROM conta_receber r JOIN cliente c ON c.id = r.cliente_id WHERE r.cancelada_em IS NULL ";

    private static final String CARTAO = "SELECT data_prevista, 'CARTAO', TRUE, descricao, valor_bruto - valor_taxa, "
            + "CASE WHEN recebido_em IS NULL THEN valor_bruto - valor_taxa ELSE 0 END "
            + "FROM recebivel_cartao WHERE cancelado_em IS NULL ";

    private static final String PAGAR = "SELECT vencimento, 'PAGAR', FALSE, descricao, valor, valor - valor_pago "
            + "FROM conta_pagar WHERE cancelada_em IS NULL ";

    /** As despesas fixas dos meses que ainda nao viraram conta a pagar. */
    private static final String FIXAS = "SELECT proximo_dia_util(LEAST(m.mes::date + d.dia_vencimento - 1, "
            + "(m.mes + INTERVAL '1 month' - INTERVAL '1 day')::date)), 'FIXA', FALSE, d.descricao, d.valor, d.valor "
            + "FROM despesa_fixa d CROSS JOIN LATERAL generate_series(d.inicio::timestamp, "
            + "LEAST(COALESCE(d.fim, CAST(? AS date)), CAST(? AS date))::timestamp, INTERVAL '1 month') AS m(mes) "
            + "WHERE d.ativo AND m.mes > date_trunc('month', CURRENT_DATE) AND NOT EXISTS (SELECT 1 FROM conta_pagar g "
            + "WHERE g.despesa_fixa_id = d.id AND g.competencia = m.mes::date)";

    /**
     * O que vence entre as datas, pago ou nao. As despesas fixas futuras entram ate o fim; as faturas de cartao ainda
     * abertas ficam fora daqui.
     */
    public List<Vencimento> vencimentos(LocalDate inicio, LocalDate fim) {
        String sql = "SELECT * FROM (" + String.join(" UNION ALL ", RECEBER, CARTAO, PAGAR, FIXAS)
                + ") AS v WHERE data BETWEEN ? AND ? ORDER BY data, entrada DESC, descricao";
        return jdbcTemplate.query(sql, (rs, rowNum) -> new Vencimento(rs.getDate("data").toLocalDate(),
                        rs.getString("tipo"), rs.getBoolean("entrada"), rs.getString("descricao"),
                        Dinheiro.ler(rs, "valor"), Dinheiro.ler(rs, "pendente")),
                Date.valueOf(fim), Date.valueOf(fim), Date.valueOf(inicio), Date.valueOf(fim));
    }

    /** O que venceu antes da data e segue em aberto. */
    public BigDecimal atrasado(boolean entrada, LocalDate antesDe) {
        String sql = "SELECT COALESCE(SUM(pendente), 0) FROM ("
                + (entrada ? RECEBER + " UNION ALL " + CARTAO : PAGAR)
                + ") AS v(data, tipo, entrada, descricao, valor, pendente) WHERE data < ?";
        return Dinheiro.arredondar(jdbcTemplate.queryForObject(sql, BigDecimal.class, Date.valueOf(antesDe)));
    }
}
