package com.storebase.repository;

import com.storebase.model.TesteRestauracao.Execucao;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/** Tabelas do banco todo (global.sql). */
@Repository
public class TesteRestauracaoRepository {

    @Autowired
    private JdbcTemplate jdbc;

    public boolean mensal() {
        return jdbc.query("SELECT mensal FROM configuracao_teste_restauracao WHERE id = 1",
                (rs, n) -> rs.getBoolean(1)).stream().findFirst().orElse(false);
    }

    public void salvarMensal(boolean mensal) {
        jdbc.update("INSERT INTO configuracao_teste_restauracao (id, mensal) VALUES (1, ?) "
                + "ON CONFLICT (id) DO UPDATE SET mensal = EXCLUDED.mensal", mensal);
    }

    public void registrar(LocalDateTime inicio, LocalDateTime fim, boolean sucesso, boolean automatico,
                          String arquivo, LocalDateTime backupDe, Integer tabelas, Long linhas, String detalhe,
                          Integer usuario) {
        jdbc.update("INSERT INTO teste_restauracao (inicio, fim, sucesso, automatico, arquivo, backup_de, tabelas, "
                        + "linhas, detalhe, usuario_id) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)", inicio, fim, sucesso,
                automatico, arquivo, backupDe, tabelas, linhas,
                detalhe.length() > 1000 ? detalhe.substring(0, 1000) : detalhe, usuario);
    }

    public List<Execucao> ultimas(int quantas) {
        return jdbc.query("SELECT t.*, u.nome AS funcionario FROM teste_restauracao t "
                        + "LEFT JOIN usuario u ON u.id = t.usuario_id ORDER BY t.inicio DESC, t.id DESC LIMIT ?",
                (rs, n) -> new Execucao(rs.getInt("id"), rs.getObject("inicio", LocalDateTime.class),
                        rs.getObject("fim", LocalDateTime.class), rs.getBoolean("sucesso"),
                        rs.getBoolean("automatico"), rs.getString("arquivo"),
                        rs.getObject("backup_de", LocalDateTime.class), rs.getObject("tabelas", Integer.class),
                        rs.getObject("linhas", Long.class), rs.getString("detalhe"), rs.getString("funcionario")),
                quantas);
    }
}
