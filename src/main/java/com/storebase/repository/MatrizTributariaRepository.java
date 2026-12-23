package com.storebase.repository;

import com.storebase.model.RegraTributaria;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Nao ha exclusao: a regra e encerrada preenchendo o fim da vigencia. */
@Repository
public class MatrizTributariaRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private static final RowMapper<RegraTributaria> MAPPER = (rs, rowNum) -> new RegraTributaria(
            rs.getLong("id"), rs.getString("ncm"), rs.getString("uf_destino"), rs.getString("codigo_ibge_destino"),
            rs.getObject("vigencia_inicio", LocalDate.class), rs.getObject("vigencia_fim", LocalDate.class),
            rs.getString("cst_ibs_cbs"), rs.getString("c_class_trib"),
            rs.getBigDecimal("aliq_cbs"), rs.getBigDecimal("aliq_ibs_uf"), rs.getBigDecimal("aliq_ibs_mun"),
            rs.getBigDecimal("perc_reducao"), rs.getBigDecimal("aliq_is"), rs.getBigDecimal("valor_is_unitario"),
            rs.getString("cst_icms"), rs.getBigDecimal("aliq_icms"),
            rs.getString("cst_ipi"), rs.getBigDecimal("aliq_ipi"),
            rs.getBigDecimal("perc_reducao_icms"), rs.getBigDecimal("mva_st"), rs.getBigDecimal("aliq_icms_st"));

    /** A regra do municipio ganha da regra da UF. */
    public Optional<RegraTributaria> buscarVigente(String ncm, String uf, String codigoIbge, LocalDate data) {
        String sql = "SELECT * FROM matriz_tributaria WHERE ncm = ? AND uf_destino = ? "
                + "AND (codigo_ibge_destino = ? OR codigo_ibge_destino IS NULL) "
                + "AND vigencia_inicio <= ? AND (vigencia_fim IS NULL OR vigencia_fim >= ?) "
                + "ORDER BY codigo_ibge_destino NULLS LAST LIMIT 1";
        return jdbcTemplate.query(sql, MAPPER, ncm, uf, codigoIbge, data, data).stream().findFirst();
    }

    /** NCM e UF nulos nao filtram. */
    public List<RegraTributaria> listar(String ncm, String uf) {
        StringBuilder sql = new StringBuilder("SELECT * FROM matriz_tributaria WHERE TRUE");
        List<Object> parametros = new ArrayList<>();
        if (ncm != null) {
            sql.append(" AND ncm = ?");
            parametros.add(ncm);
        }
        if (uf != null) {
            sql.append(" AND uf_destino = ?");
            parametros.add(uf);
        }
        sql.append(" ORDER BY ncm, uf_destino, codigo_ibge_destino NULLS FIRST, vigencia_inicio DESC");
        return jdbcTemplate.query(sql.toString(), MAPPER, parametros.toArray());
    }

    /** Outra regra do mesmo NCM e destino com algum dia em comum. O id da propria regra fica de fora. */
    public Optional<RegraTributaria> buscarSobreposta(RegraTributaria regra) {
        String sql = "SELECT * FROM matriz_tributaria WHERE ncm = ? AND uf_destino = ? "
                + "AND codigo_ibge_destino IS NOT DISTINCT FROM CAST(? AS VARCHAR) "
                + "AND id <> ? "
                + "AND vigencia_inicio <= COALESCE(CAST(? AS DATE), DATE 'infinity') "
                + "AND COALESCE(vigencia_fim, DATE 'infinity') >= ? "
                + "ORDER BY vigencia_inicio LIMIT 1";
        return jdbcTemplate.query(sql, MAPPER, regra.ncm(), regra.ufDestino(), regra.codigoIbgeDestino(),
                regra.id() == null ? 0L : regra.id(), regra.vigenciaFim(), regra.vigenciaInicio())
                .stream().findFirst();
    }

    public Long inserir(RegraTributaria regra) {
        String sql = "INSERT INTO matriz_tributaria (ncm, uf_destino, codigo_ibge_destino, vigencia_inicio, "
                + "vigencia_fim, cst_ibs_cbs, c_class_trib, aliq_cbs, aliq_ibs_uf, aliq_ibs_mun, perc_reducao, "
                + "aliq_is, valor_is_unitario, cst_icms, aliq_icms, cst_ipi, aliq_ipi, "
                + "perc_reducao_icms, mva_st, aliq_icms_st) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?) RETURNING id";
        return jdbcTemplate.queryForObject(sql, Long.class, campos(regra).toArray());
    }

    /** Devolve quantas linhas mudaram: zero quando a regra nao existe. */
    public int atualizar(RegraTributaria regra) {
        String sql = "UPDATE matriz_tributaria SET ncm = ?, uf_destino = ?, codigo_ibge_destino = ?, "
                + "vigencia_inicio = ?, vigencia_fim = ?, cst_ibs_cbs = ?, c_class_trib = ?, aliq_cbs = ?, "
                + "aliq_ibs_uf = ?, aliq_ibs_mun = ?, perc_reducao = ?, aliq_is = ?, valor_is_unitario = ?, "
                + "cst_icms = ?, aliq_icms = ?, cst_ipi = ?, aliq_ipi = ?, "
                + "perc_reducao_icms = ?, mva_st = ?, aliq_icms_st = ? WHERE id = ?";
        List<Object> parametros = campos(regra);
        parametros.add(regra.id());
        return jdbcTemplate.update(sql, parametros.toArray());
    }

    private static List<Object> campos(RegraTributaria r) {
        List<Object> campos = new ArrayList<>(); // aceita nulo, ao contrario do List.of
        campos.add(r.ncm());
        campos.add(r.ufDestino());
        campos.add(r.codigoIbgeDestino());
        campos.add(r.vigenciaInicio());
        campos.add(r.vigenciaFim());
        campos.add(r.cstIbsCbs());
        campos.add(r.cClassTrib());
        campos.add(r.aliqCbs());
        campos.add(r.aliqIbsUf());
        campos.add(r.aliqIbsMun());
        campos.add(r.percReducao());
        campos.add(r.aliqIs());
        campos.add(r.valorIsUnitario());
        campos.add(r.cstIcms());
        campos.add(r.aliqIcms());
        campos.add(r.cstIpi());
        campos.add(r.aliqIpi());
        campos.add(r.percReducaoIcms());
        campos.add(r.mvaSt());
        campos.add(r.aliqIcmsSt());
        return campos;
    }
}
