package com.storebase.repository;

import com.storebase.model.Analise.Horario;
import com.storebase.util.Dinheiro;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Date;
import java.time.LocalDate;
import java.util.List;

@Repository
public class AnaliseVendasRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    /** Vendas por dia da semana e hora do registro. */
    public List<Horario> horarios(LocalDate inicio, LocalDate fim) {
        return jdbcTemplate.query("SELECT EXTRACT(ISODOW FROM data)::int AS dia, EXTRACT(HOUR FROM data)::int AS hora, "
                        + "COUNT(*) AS quantidade, SUM(valor_total - valor_devolvido) AS total FROM pedido "
                        + "WHERE cancelada_em IS NULL AND DATE(data) BETWEEN ? AND ? GROUP BY 1, 2 ORDER BY 1, 2",
                (rs, rowNum) -> new Horario(rs.getInt("dia"), rs.getInt("hora"), rs.getInt("quantidade"),
                        Dinheiro.ler(rs, "total")), Date.valueOf(inicio), Date.valueOf(fim));
    }

    /** As vendas de um quadrado do mapa. */
    public List<Integer> vendasNoHorario(LocalDate inicio, LocalDate fim, int dia, int hora) {
        return jdbcTemplate.queryForList("SELECT id FROM pedido WHERE cancelada_em IS NULL "
                + "AND DATE(data) BETWEEN ? AND ? AND EXTRACT(ISODOW FROM data) = ? AND EXTRACT(HOUR FROM data) = ?",
                Integer.class, Date.valueOf(inicio), Date.valueOf(fim), dia, hora);
    }
}
