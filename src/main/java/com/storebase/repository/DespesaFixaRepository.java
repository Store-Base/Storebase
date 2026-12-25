package com.storebase.repository;

import com.storebase.model.DespesaFixa;
import com.storebase.util.Dinheiro;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.Date;
import java.util.List;
import java.util.Optional;

@Repository
public class DespesaFixaRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private static final String SELECT_BASE = "SELECT d.*, f.nome AS fornecedor, to_char(d.inicio, 'YYYY-MM') AS de, "
            + "to_char(d.fim, 'YYYY-MM') AS ate FROM despesa_fixa d LEFT JOIN fornecedor f ON f.id = d.fornecedor_id ";

    private static final RowMapper<DespesaFixa> MAPPER = (rs, rowNum) -> new DespesaFixa(rs.getInt("id"),
            rs.getString("descricao"), rs.getObject("fornecedor_id", Integer.class), rs.getString("fornecedor"),
            rs.getInt("plano_conta_id"), Dinheiro.ler(rs, "valor"), rs.getInt("dia_vencimento"), rs.getString("de"),
            rs.getString("ate"), rs.getBoolean("ativo"));

    public List<DespesaFixa> listar() {
        return jdbcTemplate.query(SELECT_BASE + "ORDER BY d.ativo DESC, d.descricao", MAPPER);
    }

    public Optional<DespesaFixa> buscar(int id) {
        return jdbcTemplate.query(SELECT_BASE + "WHERE d.id = ?", MAPPER, id).stream().findFirst();
    }

    public int inserir(DespesaFixa d, Date inicio, Date fim, int funcionarioId) {
        return jdbcTemplate.queryForObject("INSERT INTO despesa_fixa (descricao, fornecedor_id, plano_conta_id, valor, "
                + "dia_vencimento, inicio, fim, ativo, usuario_id) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?) RETURNING id",
                Integer.class, d.descricao(), d.fornecedorId(), d.planoContaId(), d.valor(), d.diaVencimento(), inicio,
                fim, d.ativo(), funcionarioId);
    }

    public void atualizar(DespesaFixa d, Date inicio, Date fim) {
        jdbcTemplate.update("UPDATE despesa_fixa SET descricao = ?, fornecedor_id = ?, plano_conta_id = ?, valor = ?, "
                + "dia_vencimento = ?, inicio = ?, fim = ?, ativo = ? WHERE id = ?", d.descricao(), d.fornecedorId(),
                d.planoContaId(), d.valor(), d.diaVencimento(), inicio, fim, d.ativo(), d.id());
    }

    /**
     * Lanca em Contas a pagar os meses que faltam, ate o atual. A conta cancelada continua ocupando o mes, e por isso
     * nao volta. O vencimento que o mes nao tem cai no ultimo dia dele.
     */
    public void lancarPendentes() {
        jdbcTemplate.update("INSERT INTO conta_pagar (fornecedor_id, descricao, valor, vencimento, usuario_id, "
                + "plano_conta_id, competencia, despesa_fixa_id) "
                + "SELECT d.fornecedor_id, d.descricao, d.valor, proximo_dia_util(LEAST(m.mes::date + d.dia_vencimento - 1, "
                + "(m.mes + INTERVAL '1 month' - INTERVAL '1 day')::date)), d.usuario_id, d.plano_conta_id, "
                + "m.mes::date, d.id FROM despesa_fixa d CROSS JOIN LATERAL generate_series(d.inicio::timestamp, "
                + "LEAST(COALESCE(d.fim, CURRENT_DATE), CURRENT_DATE)::timestamp, INTERVAL '1 month') AS m(mes) "
                + "WHERE d.ativo AND NOT EXISTS (SELECT 1 FROM fechamento f WHERE f.mes = m.mes::date "
                + "AND f.reaberto_em IS NULL) ON CONFLICT (despesa_fixa_id, competencia) WHERE despesa_fixa_id IS NOT NULL "
                + "DO NOTHING");
    }
}
