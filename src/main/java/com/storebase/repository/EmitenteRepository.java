package com.storebase.repository;

import com.storebase.model.Emitente;
import com.storebase.model.RegimeTributario;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/** A tabela tem uma linha so, com id 1. */
@Repository
public class EmitenteRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private static final RowMapper<Emitente> MAPPER = (rs, rowNum) -> new Emitente(
            rs.getString("razao_social"), rs.getString("cnpj"), rs.getString("uf"),
            rs.getString("codigo_ibge"), rs.getInt("crt"), rs.getString("regime_ibs_cbs"),
            rs.getString("regime_tributario") == null ? null
                    : RegimeTributario.valueOf(rs.getString("regime_tributario")));

    public Optional<Emitente> buscar() {
        return jdbcTemplate.query("SELECT * FROM emitente WHERE id = 1", MAPPER).stream().findFirst();
    }

    public void salvar(Emitente emitente) {
        String sql = "INSERT INTO emitente (id, razao_social, cnpj, uf, codigo_ibge, crt, regime_ibs_cbs, "
                + "regime_tributario) "
                + "VALUES (1, ?, ?, ?, ?, ?, ?, ?) "
                + "ON CONFLICT (id) DO UPDATE SET razao_social = EXCLUDED.razao_social, cnpj = EXCLUDED.cnpj, "
                + "uf = EXCLUDED.uf, codigo_ibge = EXCLUDED.codigo_ibge, crt = EXCLUDED.crt, "
                + "regime_ibs_cbs = EXCLUDED.regime_ibs_cbs, regime_tributario = EXCLUDED.regime_tributario";
        jdbcTemplate.update(sql, emitente.razaoSocial(), emitente.cnpj(), emitente.uf(),
                emitente.codigoIbge(), emitente.crt(), emitente.regimeIbsCbs(),
                emitente.regimeTributario() == null ? null : emitente.regimeTributario().name());
    }
}
