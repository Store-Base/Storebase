package com.storebase.repository;

import com.storebase.model.EtapaOrdem;
import com.storebase.model.OrdemServico;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public class EtapaOrdemRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    public List<EtapaOrdem> listar() {
        return jdbcTemplate.query("SELECT * FROM etapa_ordem WHERE ativo ORDER BY posicao, id",
                (rs, n) -> new EtapaOrdem(rs.getInt("id"), rs.getString("nome"),
                        OrdemServico.Status.valueOf(rs.getString("situacao"))));
    }

    /** A lista inteira de uma vez: o que ficou de fora fica inativo. */
    public void gravar(List<EtapaOrdem> etapas) {
        jdbcTemplate.update("UPDATE etapa_ordem SET ativo = FALSE");
        for (int i = 0; i < etapas.size(); i++) {
            EtapaOrdem etapa = etapas.get(i);
            if (etapa.id() > 0 && jdbcTemplate.update("UPDATE etapa_ordem SET nome = ?, situacao = ?, posicao = ?, "
                    + "ativo = TRUE WHERE id = ?", etapa.nome(), etapa.situacao().name(), i + 1, etapa.id()) > 0) {
                continue;
            }
            jdbcTemplate.update("INSERT INTO etapa_ordem (nome, situacao, posicao) VALUES (?, ?, ?)", etapa.nome(),
                    etapa.situacao().name(), i + 1);
        }
    }
}
