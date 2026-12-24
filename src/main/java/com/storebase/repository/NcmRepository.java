package com.storebase.repository;

import com.storebase.model.Ncm;
import com.storebase.util.BuscaSql;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/** A copia local da tabela NCM. */
@Repository
public class NcmRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private static final RowMapper<Ncm> MAPPER = (rs, rowNum) ->
            new Ncm(rs.getString("codigo"), rs.getString("descricao"));

    public int quantidade() {
        Integer total = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM ncm", Integer.class);
        return total == null ? 0 : total;
    }

    public Ncm.Situacao situacao() {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) AS total, MAX(atualizado_em) AS em FROM ncm",
                (rs, rowNum) -> new Ncm.Situacao(rs.getInt("total"), rs.getObject("em", LocalDateTime.class)));
    }

    public boolean existe(String codigo) {
        return Boolean.TRUE.equals(jdbcTemplate.queryForObject("SELECT EXISTS (SELECT 1 FROM ncm WHERE codigo = ?)",
                Boolean.class, codigo));
    }

    /** Tudo ou nada: a copia anterior fica se a gravacao falhar. */
    @Transactional
    public void substituir(List<Ncm> lista) {
        jdbcTemplate.update("DELETE FROM ncm");
        jdbcTemplate.batchUpdate("INSERT INTO ncm (codigo, descricao) VALUES (?, ?) ON CONFLICT DO NOTHING",
                lista, 1000, (comando, ncm) -> {
                    comando.setString(1, ncm.codigo());
                    comando.setString(2, ncm.descricao());
                });
    }

    /** Pelo comeco do codigo, ou por palavra da descricao. */
    public List<Ncm> buscar(String termo) {
        String digitos = termo.replaceAll("[.\\s]", "");
        if (digitos.matches("\\d{2,8}")) {
            return jdbcTemplate.query("SELECT * FROM ncm WHERE codigo LIKE ? ORDER BY codigo LIMIT 50", MAPPER,
                    digitos + "%");
        }
        return jdbcTemplate.query("SELECT * FROM ncm WHERE " + BuscaSql.coluna("descricao")
                + " ORDER BY codigo LIMIT 50", MAPPER, BuscaSql.contem(termo));
    }

    /** Os produtos ativos sem NCM, com NCM incompleto ou que a tabela nao tem. */
    public List<Ncm.Problema> problemas() {
        return jdbcTemplate.query("SELECT p.id, p.nome, p.codigo, p.ncm, CASE "
                + "WHEN COALESCE(p.ncm, '') = '' THEN 'Sem NCM' "
                + "WHEN length(regexp_replace(p.ncm, '\\D', '', 'g')) <> 8 THEN 'NCM incompleto' "
                + "ELSE 'NCM fora da tabela' END AS motivo FROM produto p WHERE p.ativo AND ("
                + "length(regexp_replace(COALESCE(p.ncm, ''), '\\D', '', 'g')) <> 8 OR (EXISTS (SELECT 1 FROM ncm) "
                + "AND NOT EXISTS (SELECT 1 FROM ncm n WHERE n.codigo = regexp_replace(p.ncm, '\\D', '', 'g')))) "
                + "ORDER BY p.nome", (rs, rowNum) -> new Ncm.Problema(rs.getInt("id"), rs.getString("nome"),
                rs.getString("codigo"), rs.getString("ncm"), rs.getString("motivo")));
    }
}
