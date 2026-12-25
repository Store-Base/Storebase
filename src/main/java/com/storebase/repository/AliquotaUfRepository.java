package com.storebase.repository;

import com.storebase.model.Difal;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

@Repository
public class AliquotaUfRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private final RowMapper<Difal.Aliquota> mapper = (rs, rowNum) -> new Difal.Aliquota(rs.getString("uf"),
            rs.getString("ncm"), rs.getBigDecimal("interna"), rs.getBigDecimal("fcp"), rs.getString("fonte"),
            rs.getObject("conferido_em", LocalDate.class));

    public List<Difal.Aliquota> listar() {
        return jdbcTemplate.query("SELECT * FROM aliquota_uf ORDER BY uf, ncm", mapper);
    }

    public void salvar(Difal.Aliquota a) {
        jdbcTemplate.update("INSERT INTO aliquota_uf (uf, ncm, interna, fcp, fonte, conferido_em) "
                + "VALUES (?, ?, ?, ?, ?, ?) ON CONFLICT (uf, ncm) DO UPDATE SET interna = EXCLUDED.interna, "
                + "fcp = EXCLUDED.fcp, fonte = EXCLUDED.fonte, conferido_em = EXCLUDED.conferido_em",
                a.uf(), a.ncm(), a.interna(), a.fcp(), a.fonte(), a.conferidoEm());
    }

    public int excluir(String uf, String ncm) {
        return jdbcTemplate.update("DELETE FROM aliquota_uf WHERE uf = ? AND ncm = ?", uf, ncm);
    }
}
