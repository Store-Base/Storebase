package com.storebase.repository;

import com.storebase.model.ModeloDocumento;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.ObjectMapper;

import java.util.Optional;

/** A tabela tem uma linha so, com id 1. */
@Repository
public class ModeloDocumentoRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    public Optional<ModeloDocumento> buscar() {
        return jdbcTemplate.query("SELECT conteudo, logo FROM modelo_documento WHERE id = 1",
                (rs, rowNum) -> objectMapper.readValue(rs.getString("conteudo"), ModeloDocumento.class)
                        .comLogo(rs.getString("logo"))).stream().findFirst();
    }

    public void salvar(ModeloDocumento modelo) {
        jdbcTemplate.update("INSERT INTO modelo_documento (id, conteudo, logo) VALUES (1, ?, ?) "
                + "ON CONFLICT (id) DO UPDATE SET conteudo = EXCLUDED.conteudo, logo = EXCLUDED.logo, "
                + "revisao = modelo_documento.revisao + 1",
                objectMapper.writeValueAsString(modelo.comLogo(null)), modelo.logo());
    }
}
