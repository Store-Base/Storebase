package com.storebase.backup;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;

/**
 * Restaura um arquivo de backup num banco criado so para isso, tira a impressao dele e o apaga. O banco em uso nunca
 * e o destino: o nome e sorteado, com um comeco proprio.
 */
@Component
public class ProgramaRestauracao {

    private static final Logger log = LoggerFactory.getLogger(ProgramaRestauracao.class);
    static final String COMECO = "storebase_teste_restauracao_";

    @Autowired
    private ProgramaBackup programa;

    @Autowired
    private ObjectProvider<DataSource> banco;

    public Map<String, String> restaurar(Path arquivo) {
        DataSource dados = banco.getObject();
        byte[] sorteio = new byte[6];
        new SecureRandom().nextBytes(sorteio);
        String nome = COMECO + HexFormat.of().formatHex(sorteio);
        apagarSobras(dados);
        criar(dados, nome);
        try {
            Matcher partes = programa.endereco();
            List<String> comando = new ArrayList<>(programa.conexaoPara("pg_restore", partes));
            comando.addAll(List.of("--no-owner", "--no-privileges", "--exit-on-error", "--dbname", nome,
                    arquivo.toString()));
            programa.rodar("pg_restore", comando);
            return impressao(partes, nome);
        } finally {
            apagar(dados, nome);
        }
    }

    private Map<String, String> impressao(Matcher partes, String nome) {
        // O mesmo endereco, com as mesmas opcoes, trocando so o nome do banco.
        String original = partes.pattern().matcher("").reset(programa.url()).replaceFirst("");
        String endereco = "jdbc:postgresql://" + partes.group(1)
                + (partes.group(2) == null ? "" : ":" + partes.group(2)) + "/" + nome + original;
        try (Connection conexao = DriverManager.getConnection(endereco, programa.usuario(), programa.senha())) {
            conexao.setAutoCommit(false);
            return ImpressaoBanco.de(conexao);
        } catch (SQLException e) {
            throw new IllegalStateException("Não consegui ler o banco restaurado: " + e.getMessage());
        }
    }

    /** Com a mesma codificacao e ordenacao do banco em uso. */
    private void criar(DataSource dados, String nome) {
        try (Connection conexao = dados.getConnection(); Statement comando = conexao.createStatement()) {
            String opcoes;
            try (ResultSet rs = comando.executeQuery("SELECT pg_encoding_to_char(encoding), datcollate, datctype "
                    + "FROM pg_database WHERE datname = current_database()")) {
                rs.next();
                opcoes = " ENCODING " + texto(rs.getString(1)) + " LC_COLLATE " + texto(rs.getString(2))
                        + " LC_CTYPE " + texto(rs.getString(3));
            }
            comando.execute("CREATE DATABASE " + nome + " TEMPLATE template0" + opcoes);
        } catch (SQLException e) {
            if ("42501".equals(e.getSQLState())) {
                throw new IllegalStateException("O usuário \"" + programa.usuario() + "\" do banco não pode criar "
                        + "o banco de teste. No PostgreSQL, rode: ALTER ROLE \"" + programa.usuario()
                        + "\" CREATEDB;");
            }
            throw new IllegalStateException("Não consegui criar o banco de teste: " + e.getMessage());
        }
    }

    private static String texto(String valor) {
        return "'" + valor.replace("'", "''") + "'";
    }

    /** Bancos de teste que ficaram para tras, como quando o computador desligou no meio. */
    private void apagarSobras(DataSource dados) {
        List<String> sobras = new ArrayList<>();
        try (Connection conexao = dados.getConnection(); Statement comando = conexao.createStatement();
             ResultSet rs = comando.executeQuery("SELECT datname FROM pg_database WHERE datname ~ '^" + COMECO
                     + "[0-9a-f]{12}$' AND pg_get_userbyid(datdba) = current_user")) {
            while (rs.next()) {
                sobras.add(rs.getString(1));
            }
        } catch (SQLException e) {
            log.warn("Não conferi as sobras de testes anteriores: {}", e.getMessage());
        }
        sobras.forEach(nome -> apagar(dados, nome));
    }

    private void apagar(DataSource dados, String nome) {
        try (Connection conexao = dados.getConnection(); Statement comando = conexao.createStatement()) {
            comando.execute("DROP DATABASE IF EXISTS " + nome);
        } catch (SQLException e) {
            log.warn("Não apaguei o banco de teste {}: {}", nome, e.getMessage());
        }
    }
}
