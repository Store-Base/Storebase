package com.storebase.repository;

import com.storebase.model.AvisoEstoque;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.Optional;

/** A tabela tem no maximo uma linha, com id 1. */
@Repository
public class AvisoEstoqueRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    /** Vazio enquanto ninguem configurou. */
    public Optional<AvisoEstoque> buscar() {
        return jdbcTemplate.query("SELECT aviso_ligado, destinatarios, hora, ultimo_envio, ultimo_erro "
                        + "FROM configuracao_aviso WHERE id = 1",
                (rs, linha) -> new AvisoEstoque(rs.getBoolean("aviso_ligado"), rs.getString("destinatarios"),
                        rs.getInt("hora"), rs.getObject("ultimo_envio", LocalDate.class), rs.getString("ultimo_erro")))
                .stream().findFirst();
    }

    /** O erro antigo sai: era da configuracao anterior. */
    public void salvar(boolean ligado, String destinatarios, int hora) {
        jdbcTemplate.update("INSERT INTO configuracao_aviso (id, aviso_ligado, destinatarios, hora) VALUES (1, ?, ?, ?) "
                + "ON CONFLICT (id) DO UPDATE SET aviso_ligado = EXCLUDED.aviso_ligado, "
                + "destinatarios = EXCLUDED.destinatarios, hora = EXCLUDED.hora, ultimo_erro = NULL",
                ligado, destinatarios, hora);
    }

    public void registrarEnvio(LocalDate dia) {
        jdbcTemplate.update("UPDATE configuracao_aviso SET ultimo_envio = ?, ultimo_erro = NULL WHERE id = 1", dia);
    }

    public void registrarErro(String erro) {
        jdbcTemplate.update("UPDATE configuracao_aviso SET ultimo_erro = ? WHERE id = 1", erro);
    }
}
