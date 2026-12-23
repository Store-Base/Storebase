package com.storebase.repository;

import com.storebase.util.Dinheiro;
import java.math.BigDecimal;
import com.storebase.model.Funcionario;
import com.storebase.security.Tela;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

@Repository
public class FuncionarioRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private static final RowMapper<Funcionario> MAPPER = (rs, rowNum) -> {
        Funcionario f = new Funcionario();
        f.setId(rs.getInt("id"));
        f.setNome(rs.getString("nome"));
        f.setCargo(rs.getString("cargo"));
        f.setLogin(rs.getString("login"));
        f.setSenha(rs.getString("senha"));
        f.setSalario(Dinheiro.ler(rs, "salario"));
        f.setAtivo(rs.getBoolean("ativo")); // Lendo o dado do banco e setando no objeto
        f.setTrocarSenha(rs.getBoolean("trocar_senha"));
        f.setVersaoSessao(rs.getInt("versao_sessao"));
        f.setTelas(lerTelas(rs.getString("telas")));
        f.setEmpresas(lerEmpresas(rs.getString("empresas")));
        return f;
    };

    /** Uma tela que saiu do sistema e ignorada. */
    private static Set<Tela> lerTelas(String gravadas) {
        return gravadas == null ? null : Arrays.stream(Tela.values())
                .filter(tela -> List.of(gravadas.split(",")).contains(tela.name()))
                .collect(Collectors.toCollection(() -> EnumSet.noneOf(Tela.class)));
    }

    private static String gravarTelas(Funcionario funcionario) {
        return funcionario.semTelasInformadas() ? null
                : funcionario.getTelas().stream().map(Tela::name).collect(Collectors.joining(","));
    }

    private static Set<Integer> lerEmpresas(String gravadas) {
        return gravadas == null ? null : Arrays.stream(gravadas.split(","))
                .filter(id -> !id.isBlank()).map(Integer::valueOf).collect(Collectors.toSet());
    }

    private static String gravarEmpresas(Funcionario funcionario) {
        return funcionario.semEmpresasInformadas() ? null
                : funcionario.getEmpresas().stream().map(String::valueOf).collect(Collectors.joining(","));
    }

    public void liberarEmpresa(Funcionario funcionario, int empresaId) {
        Set<Integer> empresas = new TreeSet<>(funcionario.getEmpresas());
        empresas.add(empresaId);
        jdbcTemplate.update("UPDATE usuario SET empresas = ? WHERE id = ?",
                empresas.stream().map(String::valueOf).collect(Collectors.joining(",")), funcionario.getId());
    }

    public void salvar(Funcionario funcionario) {
        String sql = "INSERT INTO usuario (nome, cargo, login, senha, salario, telas, empresas) VALUES (?, ?, ?, ?, ?, ?, ?)";
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(conn -> {
            PreparedStatement stmt = conn.prepareStatement(sql, new String[]{"id"});
            stmt.setString(1, funcionario.getNome());
            stmt.setString(2, funcionario.getCargo());
            stmt.setString(3, funcionario.getLogin());
            stmt.setString(4, funcionario.getSenha());
            stmt.setBigDecimal(5, funcionario.getSalario());
            stmt.setString(6, gravarTelas(funcionario));
            stmt.setString(7, gravarEmpresas(funcionario));
            return stmt;
        }, keyHolder);
        funcionario.setId(keyHolder.getKey().intValue());
    }

    public void atualizar(Funcionario funcionario) {
        // SQL ajustado para incluir o 'ativo'
        String sql = "UPDATE usuario SET nome=?, cargo=?, login=?, senha=?, salario=?, ativo=?, "
                + "trocar_senha=?, versao_sessao=?, telas=?, empresas=? WHERE id=?";
        jdbcTemplate.update(sql,
                funcionario.getNome(), funcionario.getCargo(), funcionario.getLogin(),
                funcionario.getSenha(), funcionario.getSalario(), funcionario.isAtivo(),
                funcionario.isTrocarSenha(), funcionario.getVersaoSessao(),
                gravarTelas(funcionario), gravarEmpresas(funcionario), funcionario.getId());
    }

    public void deletar(int id) {
        // Soft Delete: em vez de DELETE, fazemos um UPDATE mudando para false
        jdbcTemplate.update("UPDATE usuario SET ativo = false WHERE id=?", id);
    }

    public Optional<Funcionario> buscarPorId(int id) {
        // Filtrando para trazer apenas usuários ativos
        String sql = "SELECT * FROM usuario WHERE id=? AND ativo = true";
        return jdbcTemplate.query(sql, MAPPER, id).stream().findFirst();
    }

    public List<Funcionario> listarTodos() {
        // Filtrando ativos antes de fazer o ORDER BY
        return jdbcTemplate.query("SELECT * FROM usuario WHERE ativo = true ORDER BY nome", MAPPER);
    }

    public Optional<Funcionario> buscarPorLogin(String login) {
        // Importante garantir que um funcionário inativo não consiga fazer login
        String sql = "SELECT * FROM usuario WHERE login=? AND ativo = true";
        return jdbcTemplate.query(sql, MAPPER, login).stream().findFirst();
    }

    public boolean existeAdministrador() {
        return Boolean.TRUE.equals(jdbcTemplate.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM usuario WHERE cargo = 'ADMINISTRADOR' AND ativo = true)", Boolean.class));
    }

    /** Senhas gravadas antes da v1.2, ainda sem hash. Inclui os inativos. */
    public List<Funcionario> listarComSenhaEmTextoPuro() {
        return jdbcTemplate.query("SELECT * FROM usuario WHERE senha NOT LIKE '$2%'", MAPPER);
    }
}
