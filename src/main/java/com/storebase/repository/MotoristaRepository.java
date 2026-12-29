package com.storebase.repository;

import com.storebase.model.Motorista;
import com.storebase.model.Motorista.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public class MotoristaRepository {
    private final JdbcTemplate jdbc;

    public MotoristaRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<Resumo> listar(LocalDate hoje) {
        return jdbc.query("""
                SELECT m.id, m.nome, right(m.cnh, 4) AS final_cnh, m.categoria, m.validade, m.ear, m.ativo,
                       COALESCE(d.nome, 'CNH') AS documento, COALESCE(d.validade, m.validade) AS primeiro
                FROM frota_motorista m
                LEFT JOIN LATERAL (
                    SELECT nome, validade FROM frota_documento
                    WHERE motorista_id = m.id AND validade < m.validade ORDER BY validade, nome LIMIT 1
                ) d ON TRUE
                ORDER BY m.ativo DESC, primeiro, m.nome, m.id
                """, (rs, i) -> {
            LocalDate primeiro = rs.getObject("primeiro", LocalDate.class);
            return new Resumo(rs.getInt("id"), rs.getString("nome"), rs.getString("final_cnh"),
                    rs.getString("categoria"), rs.getObject("validade", LocalDate.class), rs.getBoolean("ear"),
                    rs.getBoolean("ativo"), new Documento(rs.getString("documento"), primeiro), Prazo.em(primeiro, hoje));
        });
    }

    public Optional<Motorista> buscar(int id) {
        List<Documento> documentos = jdbc.query("""
                SELECT nome, validade FROM frota_documento WHERE motorista_id = ? ORDER BY validade, nome
                """, (rs, i) -> new Documento(rs.getString("nome"), rs.getObject("validade", LocalDate.class)), id);
        return jdbc.query("SELECT * FROM frota_motorista WHERE id = ?", (rs, i) ->
                new Motorista(id, rs.getString("nome"), rs.getString("cpf"), rs.getString("telefone"),
                        rs.getString("cnh"), rs.getString("categoria"), rs.getObject("validade", LocalDate.class),
                        rs.getBoolean("ear"), rs.getBoolean("ativo"), rs.getInt("revisao"), documentos), id)
                .stream().findFirst();
    }

    public int inserir(Entrada e) {
        return jdbc.queryForObject("""
                INSERT INTO frota_motorista (nome, cpf, telefone, cnh, categoria, validade, ear, ativo)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?) RETURNING id
                """, Integer.class, e.nome(), e.cpf(), e.telefone(), e.cnh(), e.categoria(), e.validade(), e.ear(), e.ativo());
    }

    public boolean atualizar(int id, Entrada e) {
        return jdbc.update("""
                UPDATE frota_motorista SET nome=?, cpf=?, telefone=?, cnh=?, categoria=?, validade=?, ear=?,
                       ativo=?, revisao=revisao+1 WHERE id=? AND revisao=?
                """, e.nome(), e.cpf(), e.telefone(), e.cnh(), e.categoria(), e.validade(), e.ear(),
                e.ativo(), id, e.revisao()) == 1;
    }

    public void substituirDocumentos(int id, List<Documento> documentos) {
        jdbc.update("DELETE FROM frota_documento WHERE motorista_id=?", id);
        for (Documento d : documentos) {
            jdbc.update("INSERT INTO frota_documento (motorista_id, nome, validade) VALUES (?, ?, ?)",
                    id, d.nome(), d.validade());
        }
    }
}
