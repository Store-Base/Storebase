package com.storebase.repository;

import com.storebase.model.Backup;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/** As duas tabelas sao do banco todo (global.sql), e nao de uma empresa. */
@Repository
public class BackupRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    /** @param ligadoEm desde quando os horarios sao cobrados; nulo, desligado */
    public record Gravada(Backup.Configuracao configuracao, LocalDateTime ligadoEm) {
    }

    private static final RowMapper<Backup.Execucao> EXECUCAO = (rs, rowNum) -> new Backup.Execucao(rs.getInt("id"),
            rs.getObject("inicio", LocalDateTime.class), rs.getObject("fim", LocalDateTime.class),
            rs.getBoolean("sucesso"), rs.getBoolean("automatico"), rs.getString("arquivo"),
            rs.getObject("tamanho", Long.class), rs.getString("erro"), rs.getString("funcionario"), rs.getString("copia"),
            rs.getString("copia_erro"));

    private static final String EXECUCOES = "SELECT e.*, u.nome AS funcionario FROM execucao_backup e "
            + "LEFT JOIN usuario u ON u.id = e.usuario_id ";

    public Optional<Gravada> buscar() {
        return jdbcTemplate.query("SELECT * FROM configuracao_backup WHERE id = 1", (rs, rowNum) -> new Gravada(
                new Backup.Configuracao(rs.getBoolean("ligado"),
                        Arrays.stream(rs.getString("dias").split(","))
                                .map(dia -> DayOfWeek.of(Integer.parseInt(dia))).toList(),
                        rs.getObject("hora", LocalTime.class), rs.getString("pasta"), rs.getInt("manter")),
                rs.getObject("ligado_em", LocalDateTime.class))).stream().findFirst();
    }

    public void salvar(Backup.Configuracao configuracao, LocalDateTime ligadoEm) {
        String dias = configuracao.dias().stream().map(dia -> String.valueOf(dia.getValue()))
                .collect(Collectors.joining(","));
        jdbcTemplate.update("INSERT INTO configuracao_backup (id, ligado, dias, hora, pasta, manter, ligado_em) "
                        + "VALUES (1, ?, ?, ?, ?, ?, ?) ON CONFLICT (id) DO UPDATE SET ligado = excluded.ligado, "
                        + "dias = excluded.dias, hora = excluded.hora, pasta = excluded.pasta, "
                        + "manter = excluded.manter, ligado_em = excluded.ligado_em",
                configuracao.ligado(), dias, configuracao.hora(), configuracao.pasta(), configuracao.manter(),
                ligadoEm);
    }

    public int registrar(LocalDateTime inicio, LocalDateTime fim, boolean sucesso, boolean automatico, String arquivo,
                         Long tamanho, String erro, Integer funcionarioId) {
        return jdbcTemplate.queryForObject("INSERT INTO execucao_backup (inicio, fim, sucesso, automatico, arquivo, "
                        + "tamanho, erro, usuario_id) VALUES (?, ?, ?, ?, ?, ?, ?, ?) RETURNING id", Integer.class,
                inicio, fim, sucesso, automatico, arquivo, tamanho, erro, funcionarioId);
    }

    public List<Backup.Execucao> ultimas(int quantas) {
        return jdbcTemplate.query(EXECUCOES + "ORDER BY e.inicio DESC, e.id DESC LIMIT ?", EXECUCAO, quantas);
    }

    /** @param senha cifrada; nula, sem senha */
    public record Copia(String pasta, byte[] senha) {
    }

    public Copia copia() {
        return jdbcTemplate.query("SELECT copia_pasta, copia_senha FROM configuracao_backup WHERE id = 1",
                (rs, rowNum) -> new Copia(rs.getString("copia_pasta"), rs.getBytes("copia_senha"))).stream()
                .findFirst().orElse(new Copia("", null));
    }

    /** A linha e a do backup automatico: sem ela, nasce com o padrao, desligado. */
    public void salvarCopia(String pasta, byte[] senha) {
        if (buscar().isEmpty()) {
            salvar(Backup.Configuracao.PADRAO, null);
        }
        jdbcTemplate.update("UPDATE configuracao_backup SET copia_pasta = ?, copia_senha = ? WHERE id = 1", pasta,
                senha);
    }

    public void registrarCopia(int execucaoId, String copia, String erro) {
        jdbcTemplate.update("UPDATE execucao_backup SET copia = ?, copia_erro = ? WHERE id = ?", copia, erro,
                execucaoId);
    }

    public Optional<Backup.Execucao> ultimoSucesso() {
        return jdbcTemplate.query(EXECUCOES + "WHERE e.sucesso ORDER BY e.inicio DESC, e.id DESC LIMIT 1", EXECUCAO)
                .stream().findFirst();
    }
}
