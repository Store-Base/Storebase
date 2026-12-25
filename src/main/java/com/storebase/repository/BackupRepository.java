package com.storebase.repository;

import com.storebase.model.Backup;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

/** As duas tabelas sao do banco todo (global.sql), e nao de uma empresa. */
@Repository
public class BackupRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private ObjectMapper json;

    /** Um backup que deu certo e tem com o que comparar. */
    public record Testavel(int id, LocalDateTime inicio, String arquivo, String copia,
                           Map<String, String> impressao) {
    }

    public void registrarImpressao(int execucaoId, Map<String, String> impressao) {
        jdbcTemplate.update("UPDATE execucao_backup SET impressao = ? WHERE id = ?",
                json.writeValueAsString(impressao), execucaoId);
    }

    /** O ultimo backup que deu certo, se tiver impressao. */
    public Optional<Testavel> ultimoTestavel() {
        return jdbcTemplate.query("SELECT id, inicio, arquivo, copia, impressao FROM execucao_backup "
                + "WHERE sucesso ORDER BY inicio DESC, id DESC LIMIT 1", (rs, rowNum) -> rs.getString("impressao")
                == null ? null : new Testavel(rs.getInt("id"), rs.getObject("inicio", LocalDateTime.class),
                rs.getString("arquivo"), rs.getString("copia"), json.readValue(rs.getString("impressao"),
                new TypeReference<Map<String, String>>() { }))).stream().filter(Objects::nonNull).findFirst();
    }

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
