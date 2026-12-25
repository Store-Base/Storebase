package com.storebase.repository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.Optional;

/** Uma linha so, do banco todo (global.sql). */
@Repository
public class TelegramRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    public record Gravada(boolean ligado, byte[] token, String chatId, int hora, boolean vendas, boolean contas,
                          boolean estoque, boolean backup, boolean nomes, LocalDate ultimoEnvio, String ultimoErro,
                          Integer falhaAvisada) {
    }

    public Optional<Gravada> buscar() {
        return jdbcTemplate.query("SELECT * FROM configuracao_telegram WHERE id = 1", (rs, rowNum) -> new Gravada(
                rs.getBoolean("ligado"), rs.getBytes("token"), rs.getString("chat_id"), rs.getInt("hora"),
                rs.getBoolean("vendas"), rs.getBoolean("contas"), rs.getBoolean("estoque"), rs.getBoolean("backup"),
                rs.getBoolean("nomes"), rs.getObject("ultimo_envio", LocalDate.class), rs.getString("ultimo_erro"),
                rs.getObject("falha_avisada", Integer.class))).stream().findFirst();
    }

    public void salvar(Gravada g) {
        jdbcTemplate.update("INSERT INTO configuracao_telegram (id, ligado, token, chat_id, hora, vendas, contas, "
                + "estoque, backup, nomes) VALUES (1, ?, ?, ?, ?, ?, ?, ?, ?, ?) ON CONFLICT (id) DO UPDATE SET "
                + "ligado = EXCLUDED.ligado, token = EXCLUDED.token, chat_id = EXCLUDED.chat_id, "
                + "hora = EXCLUDED.hora, vendas = EXCLUDED.vendas, contas = EXCLUDED.contas, "
                + "estoque = EXCLUDED.estoque, backup = EXCLUDED.backup, nomes = EXCLUDED.nomes, ultimo_erro = NULL",
                g.ligado(), g.token(), g.chatId(), g.hora(), g.vendas(), g.contas(), g.estoque(), g.backup(),
                g.nomes());
    }

    public void registrarEnvio(LocalDate dia) {
        jdbcTemplate.update("UPDATE configuracao_telegram SET ultimo_envio = ?, ultimo_erro = NULL WHERE id = 1", dia);
    }

    public void registrarErro(String erro) {
        jdbcTemplate.update("UPDATE configuracao_telegram SET ultimo_erro = ? WHERE id = 1", erro);
    }

    public void registrarFalhaAvisada(int execucaoId) {
        jdbcTemplate.update("UPDATE configuracao_telegram SET falha_avisada = ? WHERE id = 1", execucaoId);
    }
}
