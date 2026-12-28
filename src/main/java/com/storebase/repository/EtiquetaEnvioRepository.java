package com.storebase.repository;

import com.storebase.model.Destinatario;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public class EtiquetaEnvioRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    /** @param vendaId so este pedido; nulo, os ultimos 200 com cliente */
    public List<Destinatario> listar(Integer vendaId) {
        String filtro = vendaId == null ? "" : "AND p.id = " + vendaId.intValue() + " ";
        return jdbcTemplate.query("SELECT p.id, p.data, c.nome, "
                        + "CASE WHEN e.id IS NULL THEN c.logradouro ELSE e.logradouro END AS logradouro, CASE WHEN e.id IS NULL THEN c.numero ELSE e.numero END AS numero, CASE WHEN e.id IS NULL THEN c.complemento ELSE e.complemento END AS complemento, CASE WHEN e.id IS NULL THEN c.bairro ELSE e.bairro END AS bairro, CASE WHEN e.id IS NULL THEN c.cidade ELSE e.cidade END AS cidade, CASE WHEN e.id IS NULL THEN c.uf ELSE e.uf END AS uf, CASE WHEN e.id IS NULL THEN c.cep ELSE e.cep END AS cep, "
                        + "CASE WHEN e.id IS NULL THEN c.endereco END AS endereco, COALESCE(NULLIF(c.celular, ''), c.telefone) AS telefone "
                        + "FROM pedido p JOIN cliente c ON c.id = p.cliente_id LEFT JOIN cliente_endereco e ON e.id = p.endereco_id "
                        + "WHERE p.cancelada_em IS NULL " + filtro + "ORDER BY p.id DESC LIMIT 200",
                (rs, rowNum) -> new Destinatario(rs.getInt("id"),
                        rs.getTimestamp("data").toLocalDateTime().toLocalDate(), rs.getString("nome"),
                        rs.getString("logradouro"), rs.getString("numero"), rs.getString("complemento"),
                        rs.getString("bairro"), rs.getString("cidade"), rs.getString("uf"), rs.getString("cep"),
                        rs.getString("endereco"), rs.getString("telefone")));
    }
}
