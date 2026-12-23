package com.storebase.repository;

import com.storebase.model.Empresa;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.support.EncodedResource;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.List;
import java.util.Optional;

@Repository
public class EmpresaRepository {

    private static final RowMapper<Empresa> MAPPER = (rs, rowNum) -> new Empresa(rs.getInt("id"),
            rs.getString("nome"), rs.getBoolean("ativa"), rs.getString("esquema"));

    @Autowired
    private JdbcTemplate jdbcTemplate;

    public List<Empresa> listar() {
        return jdbcTemplate.query("SELECT * FROM empresa ORDER BY id", MAPPER);
    }

    public Optional<Empresa> buscar(int id) {
        return jdbcTemplate.query("SELECT * FROM empresa WHERE id = ?", MAPPER, id).stream().findFirst();
    }

    public int inserir(String nome) {
        return jdbcTemplate.queryForObject("INSERT INTO empresa (nome) VALUES (?) RETURNING id", Integer.class, nome);
    }

    public void atualizar(int id, String nome, boolean ativa) {
        jdbcTemplate.update("UPDATE empresa SET nome = ?, ativa = ? WHERE id = ?", nome, ativa, id);
    }

    public void definirEsquema(int id, String esquema) {
        jdbcTemplate.update("UPDATE empresa SET esquema = ? WHERE id = ?", esquema, id);
    }

    /** O esquema em que o sistema esta instalado, onde ficam usuario, empresa e as tabelas da empresa principal. */
    private String esquemaBase() {
        return jdbcTemplate.queryForObject(
                "SELECT table_schema FROM information_schema.tables WHERE table_name = 'empresa' "
                        + "AND table_schema = ANY (current_schemas(false)) LIMIT 1", String.class);
    }

    /** O nome do esquema de uma empresa nova. */
    public String nomeDoEsquema(int id) {
        String base = esquemaBase();
        return ("public".equals(base) ? "" : base + "_") + "empresa_" + id;
    }

    /**
     * Cria o que faltar no esquema da empresa, rodando o schema.sql nele. Tudo numa transacao: ou a empresa fica
     * completa, ou nada muda. O search_path volta ao que era.
     */
    @Transactional
    public void montarEsquema(String esquema) {
        if (!esquema.matches("[a-z0-9_]+")) {
            throw new IllegalStateException("Nome de esquema inválido: " + esquema);
        }
        String anterior = jdbcTemplate.queryForObject("SELECT current_setting('search_path')", String.class);
        // Depois do esquema novo so o da principal, para as chaves estrangeiras acharem a tabela usuario. Com o de outra
        // empresa no caminho, um comando do schema.sql poderia cair nas tabelas dela.
        String caminho = esquema + ", " + jdbcTemplate.queryForObject("SELECT quote_ident(?)", String.class, esquemaBase());
        jdbcTemplate.execute((ConnectionCallback<Void>) conexao -> {
            try (Statement comando = conexao.createStatement()) {
                comando.execute("CREATE SCHEMA IF NOT EXISTS " + esquema);
            }
            try (PreparedStatement comando = conexao.prepareStatement("SELECT set_config('search_path', ?, true)")) {
                comando.setString(1, caminho);
                comando.execute();
            }
            ScriptUtils.executeSqlScript(conexao,
                    new EncodedResource(new ClassPathResource("schema.sql"), StandardCharsets.UTF_8));
            return null;
        });
        jdbcTemplate.queryForObject("SELECT set_config('search_path', ?, true)", String.class, anterior);
    }
}
