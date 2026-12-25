package com.storebase.repository;

import com.storebase.model.CentroCusto;
import com.storebase.util.Dinheiro;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Date;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Repository
public class CentroCustoRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    public List<CentroCusto.Grupo> grupos() {
        return jdbcTemplate.query("SELECT id, nome FROM grupo_centro ORDER BY nome",
                (rs, n) -> new CentroCusto.Grupo(rs.getInt("id"), rs.getString("nome")));
    }

    public List<CentroCusto.Centro> centros() {
        return jdbcTemplate.query("SELECT c.*, g.nome AS grupo FROM centro_custo c "
                + "JOIN grupo_centro g ON g.id = c.grupo_id ORDER BY g.nome, c.nome", (rs, n) -> new CentroCusto.Centro(
                rs.getInt("id"), rs.getInt("grupo_id"), rs.getString("grupo"), rs.getString("nome"),
                rs.getBoolean("ativo")));
    }

    public int inserirGrupo(String nome) {
        return jdbcTemplate.queryForObject("INSERT INTO grupo_centro (nome) VALUES (?) RETURNING id", Integer.class,
                nome);
    }

    public void renomearGrupo(int id, String nome) {
        jdbcTemplate.update("UPDATE grupo_centro SET nome = ? WHERE id = ?", nome, id);
    }

    /** Falso se o grupo ainda tem centros. */
    public boolean excluirGrupo(int id) {
        return jdbcTemplate.update("DELETE FROM grupo_centro WHERE id = ? "
                + "AND NOT EXISTS (SELECT 1 FROM centro_custo WHERE grupo_id = ?)", id, id) == 1;
    }

    public int inserirCentro(int grupoId, String nome) {
        return jdbcTemplate.queryForObject("INSERT INTO centro_custo (grupo_id, nome) VALUES (?, ?) RETURNING id",
                Integer.class, grupoId, nome);
    }

    public void atualizarCentro(int id, int grupoId, String nome, boolean ativo) {
        jdbcTemplate.update("UPDATE centro_custo SET grupo_id = ?, nome = ?, ativo = ? WHERE id = ?", grupoId, nome,
                ativo, id);
    }

    /** Falso se ja tem gasto rateado nele: ai so da para desativar. */
    public boolean excluirCentro(int id) {
        return jdbcTemplate.update("DELETE FROM centro_custo WHERE id = ? "
                + "AND NOT EXISTS (SELECT 1 FROM rateio_centro WHERE centro_id = ?)", id, id) == 1;
    }

    private static final String SAIDAS = "SELECT 'PAGAR' AS origem, g.id::bigint AS documento_id, "
            + "COALESCE(g.competencia, g.vencimento) AS data, g.descricao, "
            + "COALESCE(g.plano_conta_id, CASE WHEN g.entrada_id IS NOT NULL THEN c.compra_mercadoria "
            + "ELSE c.conta_pagar END) AS tipo_id, g.valor, g.despesa_fixa_id FROM conta_pagar g "
            + "CROSS JOIN configuracao_plano c WHERE g.cancelada_em IS NULL AND NOT g.fatura_cartao "
            + "UNION ALL SELECT 'CARTAO', k.id, k.data, k.descricao, COALESCE(k.plano_conta_id, c.conta_pagar), "
            + "k.valor, NULL FROM compra_cartao k CROSS JOIN configuracao_plano c WHERE k.cancelada_em IS NULL "
            + "UNION ALL SELECT 'BANCO', m.id, m.data, m.descricao, COALESCE(m.plano_conta_id, c.conta_pagar), "
            + "-m.valor, NULL FROM movimento_bancario m CROSS JOIN configuracao_plano c "
            + "WHERE m.tipo = 'LANCAMENTO' AND m.valor < 0 AND m.cancelado_em IS NULL";

    /** Uma despesa do periodo, ainda sem o rateio. */
    public record Saida(String origem, long documentoId, LocalDate data, String descricao, String tipo,
                        java.math.BigDecimal valor, Integer despesaFixaId) {
    }

    public List<Saida> saidas(LocalDate inicio, LocalDate fim) {
        return jdbcTemplate.query("SELECT s.*, p.nome AS tipo FROM (" + SAIDAS + ") s "
                + "JOIN plano_conta p ON p.id = s.tipo_id WHERE s.data BETWEEN ? AND ? ORDER BY s.data, s.documento_id",
                (rs, n) -> new Saida(rs.getString("origem"), rs.getLong("documento_id"),
                        rs.getDate("data").toLocalDate(), rs.getString("descricao"), rs.getString("tipo"),
                        Dinheiro.ler(rs, "valor"), rs.getObject("despesa_fixa_id", Integer.class)),
                Date.valueOf(inicio), Date.valueOf(fim));
    }

    public boolean existeDespesa(String origem, long documentoId) {
        String sql = origem.equals("FIXA") ? "SELECT EXISTS (SELECT 1 FROM despesa_fixa WHERE id = ?)"
                : "SELECT EXISTS (SELECT 1 FROM (" + SAIDAS + ") s WHERE s.documento_id = ? AND s.origem = '"
                + (origem.equals("PAGAR") ? "PAGAR" : origem.equals("CARTAO") ? "CARTAO" : "BANCO") + "')";
        return Boolean.TRUE.equals(jdbcTemplate.queryForObject(sql, Boolean.class, documentoId));
    }

    /** O rateio de cada documento, pela chave "ORIGEM:id". */
    public Map<String, List<CentroCusto.Parte>> rateios() {
        Map<String, List<CentroCusto.Parte>> rateios = new HashMap<>();
        jdbcTemplate.query("SELECT * FROM rateio_centro ORDER BY centro_id", rs -> {
            rateios.computeIfAbsent(rs.getString("origem") + ":" + rs.getLong("documento_id"), c -> new ArrayList<>())
                    .add(new CentroCusto.Parte(rs.getInt("centro_id"), rs.getBigDecimal("percentual")));
        });
        return rateios;
    }

    public List<CentroCusto.Parte> rateio(String origem, long documentoId) {
        return jdbcTemplate.query("SELECT * FROM rateio_centro WHERE origem = ? AND documento_id = ? "
                + "ORDER BY centro_id", (rs, n) -> new CentroCusto.Parte(rs.getInt("centro_id"),
                rs.getBigDecimal("percentual")), origem, documentoId);
    }

    /** A conta nasceu de uma despesa fixa? */
    public Integer despesaFixaDaConta(long contaPagarId) {
        return jdbcTemplate.queryForList("SELECT despesa_fixa_id FROM conta_pagar WHERE id = ?", Integer.class,
                contaPagarId).stream().findFirst().orElse(null);
    }

    public void gravarRateio(String origem, long documentoId, List<CentroCusto.Parte> partes) {
        jdbcTemplate.update("DELETE FROM rateio_centro WHERE origem = ? AND documento_id = ?", origem, documentoId);
        for (CentroCusto.Parte parte : partes) {
            jdbcTemplate.update("INSERT INTO rateio_centro (origem, documento_id, centro_id, percentual) "
                    + "VALUES (?, ?, ?, ?)", origem, documentoId, parte.centroId(), parte.percentual());
        }
    }
}
