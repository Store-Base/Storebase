package com.storebase.repository;

import com.storebase.model.Recente;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public class RecenteRepository {

    /** Quantos ficam guardados de cada pessoa. */
    private static final int GUARDADOS = 40;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    public record Aberto(Recente.Tipo tipo, int id) {
    }

    public void registrar(int usuario, Recente.Tipo tipo, int id) {
        jdbcTemplate.update("INSERT INTO recente (usuario_id, tipo, registro_id) VALUES (?, ?, ?) "
                + "ON CONFLICT (usuario_id, tipo, registro_id) DO UPDATE SET quando = clock_timestamp()",
                usuario, tipo.name(), id);
        jdbcTemplate.update("DELETE FROM recente WHERE usuario_id = ? AND (tipo, registro_id) IN "
                + "(SELECT tipo, registro_id FROM recente WHERE usuario_id = ? ORDER BY quando DESC OFFSET "
                + GUARDADOS + ")", usuario, usuario);
    }

    /** Do mais recente para o mais antigo. */
    public List<Aberto> daPessoa(int usuario) {
        return jdbcTemplate.query("SELECT tipo, registro_id FROM recente WHERE usuario_id = ? ORDER BY quando DESC",
                (rs, rowNum) -> new Aberto(Recente.Tipo.valueOf(rs.getString("tipo")), rs.getInt("registro_id")),
                usuario);
    }

    /** Vazio quando o registro nao existe mais. */
    public Optional<Recente> descrever(Recente.Tipo tipo, int id) {
        return jdbcTemplate.query(tipo.consulta(), (rs, rowNum) -> new Recente(tipo, id, rs.getString("titulo"),
                rs.getString("detalhe")), id).stream().findFirst();
    }
}
