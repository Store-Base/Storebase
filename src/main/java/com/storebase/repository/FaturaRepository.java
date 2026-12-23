package com.storebase.repository;

import com.storebase.model.Fatura;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.Date;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public class FaturaRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private ContaReceberRepository contaRepository;

    private static final String SELECT_BASE = "SELECT f.*, c.nome AS cliente, c.cpf AS documento FROM fatura f "
            + "JOIN cliente c ON c.id = f.cliente_id ";

    private RowMapper<Fatura> mapper() {
        return (rs, rowNum) -> new Fatura(rs.getInt("id"), rs.getInt("cliente_id"), rs.getString("cliente"),
                rs.getString("documento"), rs.getDate("emissao").toLocalDate(), rs.getDate("vencimento").toLocalDate(),
                rs.getString("observacao"), rs.getTimestamp("cancelada_em") != null,
                contaRepository.listarDaFatura(rs.getInt("id")));
    }

    public List<Fatura> listar() {
        return jdbcTemplate.query(SELECT_BASE + "ORDER BY f.id DESC", mapper());
    }

    public Optional<Fatura> buscarPorId(int id) {
        return jdbcTemplate.query(SELECT_BASE + "WHERE f.id = ?", mapper(), id).stream().findFirst();
    }

    public int inserir(int clienteId, LocalDate vencimento, String observacao, int funcionarioId) {
        Integer id = jdbcTemplate.queryForObject("INSERT INTO fatura (cliente_id, vencimento, observacao, usuario_id) "
                + "VALUES (?, ?, ?, ?) RETURNING id", Integer.class, clienteId, Date.valueOf(vencimento), observacao,
                funcionarioId);
        return id == null ? 0 : id;
    }

    public void cancelar(int id) {
        jdbcTemplate.update("UPDATE fatura SET cancelada_em = clock_timestamp() "
                + "WHERE id = ? AND cancelada_em IS NULL", id);
    }
}
