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
        return jdbcTemplate.query("SELECT p.id, p.data, c.nome, c.logradouro, c.numero, c.complemento, c.bairro, "
                        + "c.cidade, c.uf, c.cep, c.endereco, COALESCE(NULLIF(c.celular, ''), c.telefone) AS telefone "
                        + "FROM pedido p JOIN cliente c ON c.id = p.cliente_id WHERE p.cancelada_em IS NULL "
                        + filtro + "ORDER BY p.id DESC LIMIT 200",
                (rs, rowNum) -> new Destinatario(rs.getInt("id"),
                        rs.getTimestamp("data").toLocalDateTime().toLocalDate(), rs.getString("nome"),
                        rs.getString("logradouro"), rs.getString("numero"), rs.getString("complemento"),
                        rs.getString("bairro"), rs.getString("cidade"), rs.getString("uf"), rs.getString("cep"),
                        rs.getString("endereco"), rs.getString("telefone")));
    }
}
