package com.storebase.repository;

import com.storebase.model.VendaPerdida;
import com.storebase.util.Dinheiro;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.Date;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public class VendaPerdidaRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private static final RowMapper<VendaPerdida.Motivo> MOTIVO = (rs, rowNum) -> new VendaPerdida.Motivo(
            rs.getInt("id"), rs.getString("nome"), rs.getBoolean("ativo"));

    public List<VendaPerdida.Motivo> listarMotivos() {
        return jdbcTemplate.query("SELECT * FROM motivo_perda ORDER BY ativo DESC, id", MOTIVO);
    }

    public Optional<VendaPerdida.Motivo> buscarMotivo(int id) {
        return jdbcTemplate.query("SELECT * FROM motivo_perda WHERE id = ?", MOTIVO, id).stream().findFirst();
    }

    public void inserirMotivo(String nome) {
        jdbcTemplate.update("INSERT INTO motivo_perda (nome) VALUES (?)", nome);
    }

    public void atualizarMotivo(VendaPerdida.Motivo motivo) {
        jdbcTemplate.update("UPDATE motivo_perda SET nome = ?, ativo = ? WHERE id = ?", motivo.nome(), motivo.ativo(),
                motivo.id());
    }

    /** Falso se o orcamento ja nao estava aberto. */
    public boolean marcar(int orcamentoId, int motivoId, String observacao, int funcionarioId) {
        return jdbcTemplate.update("UPDATE orcamento SET status = 'perdido', motivo_perda_id = ?, observacao_perda = ?, "
                + "perdido_em = clock_timestamp(), perdido_por = ? WHERE id = ? AND status = 'aberto'",
                motivoId, observacao, funcionarioId, orcamentoId) == 1;
    }

    public boolean reabrir(int orcamentoId) {
        return jdbcTemplate.update("UPDATE orcamento SET status = 'aberto', motivo_perda_id = NULL, "
                + "observacao_perda = NULL, perdido_em = NULL, perdido_por = NULL "
                + "WHERE id = ? AND status = 'perdido'", orcamentoId) == 1;
    }

    /** Os marcados como perdidos entre as datas, do mais recente para o mais antigo. */
    public List<VendaPerdida.Orcamento> perdidos(LocalDate inicio, LocalDate fim) {
        return jdbcTemplate.query("SELECT o.id, o.perdido_em, o.nome_comprador, u.nome AS vendedor, m.nome AS motivo, "
                + "o.observacao_perda, o.valor_total FROM orcamento o "
                + "JOIN motivo_perda m ON m.id = o.motivo_perda_id JOIN usuario u ON u.id = o.usuario_id "
                + "WHERE o.status = 'perdido' AND CAST(o.perdido_em AS date) BETWEEN ? AND ? "
                + "ORDER BY o.perdido_em DESC, o.id DESC", (rs, rowNum) -> new VendaPerdida.Orcamento(rs.getInt("id"),
                rs.getObject("perdido_em", LocalDateTime.class), rs.getString("nome_comprador"),
                rs.getString("vendedor"), rs.getString("motivo"), rs.getString("observacao_perda"),
                Dinheiro.ler(rs, "valor_total")), Date.valueOf(inicio), Date.valueOf(fim));
    }

    /** Dos orcamentos feitos entre as datas: total, convertidos e perdidos. */
    public int[] situacaoDosFeitos(LocalDate inicio, LocalDate fim) {
        return jdbcTemplate.queryForObject("SELECT COUNT(*), "
                + "COUNT(*) FILTER (WHERE status NOT IN ('aberto', 'perdido')), "
                + "COUNT(*) FILTER (WHERE status = 'perdido') FROM orcamento "
                + "WHERE CAST(data AS date) BETWEEN ? AND ?",
                (rs, rowNum) -> new int[]{rs.getInt(1), rs.getInt(2), rs.getInt(3)},
                Date.valueOf(inicio), Date.valueOf(fim));
    }
}
