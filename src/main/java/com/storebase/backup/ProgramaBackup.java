package com.storebase.backup;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.io.File;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Chama o pg_dump, que vem com o PostgreSQL, com o mesmo banco, usuario e senha do sistema. O formato e o mesmo do
 * scripts\backup.ps1: a restauracao do README vale para os dois.
 */
@Component
public class ProgramaBackup {

    static final Pattern URL = Pattern.compile("^jdbc:postgresql://([^:/?]+)(?::(\\d+))?/([^?]+)");
    private static final long MINUTOS_NO_MAXIMO = 30;
    private static final Logger log = LoggerFactory.getLogger(ProgramaBackup.class);

    /** Lido so na hora do backup: os testes sem banco sobem sem as variaveis DB_*. */
    @Autowired
    private Environment ambiente;

    /** Para quem instalou o PostgreSQL num lugar fora do comum. */
    @Value("${storebase.backup.pg-dump:}")
    private String caminhoInformado;

    /** Sem banco, como nos testes, o backup sai sem impressao. */
    @Autowired
    private ObjectProvider<DataSource> banco;

    /**
     * Grava o banco inteiro no destino. A mensagem da falha e a que aparece para o administrador.
     *
     * @return a impressao de cada tabela no mesmo instante do arquivo, ou nulo se nao deu para tirar
     */
    public Map<String, String> gerar(Path destino) {
        DataSource dados = banco.getIfAvailable();
        if (dados == null) {
            copiar(destino, null);
            return null;
        }
        try (Connection conexao = dados.getConnection()) {
            String instante = null;
            try {
                conexao.setAutoCommit(false);
                conexao.setTransactionIsolation(Connection.TRANSACTION_REPEATABLE_READ);
                try (Statement comando = conexao.createStatement();
                     ResultSet rs = comando.executeQuery("SELECT pg_export_snapshot()")) {
                    rs.next();
                    instante = rs.getString(1);
                }
            } catch (SQLException e) {
                log.warn("Backup sem impressão das tabelas: {}", e.getMessage());
            }
            try {
                // O pg_dump le o banco como esta transacao o ve.
                copiar(destino, instante);
                return instante == null ? null : ImpressaoBanco.de(conexao);
            } catch (SQLException e) {
                log.warn("Backup sem impressão das tabelas: {}", e.getMessage());
                return null;
            } finally {
                conexao.rollback();
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Não consegui ler o banco para o backup: " + e.getMessage());
        }
    }

    private void copiar(Path destino, String instante) {
        Matcher partes = endereco();
        List<String> comando = new ArrayList<>(conexaoPara("pg_dump", partes));
        comando.addAll(List.of("--format", "custom", "--file", destino.toString()));
        if (instante != null) {
            comando.add("--snapshot=" + instante);
        }
        comando.add(partes.group(3));
        rodar("pg_dump", comando);
    }

    String url() {
        return ambiente.getRequiredProperty("spring.datasource.url");
    }

    Matcher endereco() {
        Matcher partes = URL.matcher(url());
        if (!partes.find()) {
            throw new IllegalStateException("DB_URL precisa ter o formato jdbc:postgresql://servidor:porta/banco.");
        }
        return partes;
    }

    String usuario() {
        return ambiente.getRequiredProperty("spring.datasource.username");
    }

    String senha() {
        return ambiente.getRequiredProperty("spring.datasource.password");
    }

    /** O programa do PostgreSQL com o servidor e o usuario do sistema. */
    List<String> conexaoPara(String nome, Matcher partes) {
        return List.of(programa(nome), "--host", partes.group(1), "--port",
                partes.group(2) == null ? "5432" : partes.group(2), "--username", usuario(), "--no-password");
    }

    void rodar(String nome, List<String> comando) {
        ProcessBuilder processo = new ProcessBuilder(comando);
        processo.environment().put("PGPASSWORD", senha());
        if (nome.equals("pg_restore")) {
            // Em ingles, para o teste de restauracao reconhecer o que o pg_restore escreve.
            processo.environment().put("LC_MESSAGES", "C");
            processo.environment().put("LANGUAGE", "C");
        }
        Path saida = null;
        try {
            saida = Files.createTempFile(nome, ".log");
            processo.redirectErrorStream(true).redirectOutput(saida.toFile());
            Process rodando = processo.start();
            if (!rodando.waitFor(MINUTOS_NO_MAXIMO, TimeUnit.MINUTES)) {
                rodando.destroyForcibly();
                throw new IllegalStateException("O " + nome + " passou de " + MINUTOS_NO_MAXIMO
                        + " minutos e foi interrompido.");
            }
            if (rodando.exitValue() != 0) {
                String mensagem = new String(Files.readAllBytes(saida), Charset.defaultCharset()).strip();
                throw new IllegalStateException("O " + nome + " falhou: "
                        + (mensagem.isEmpty() ? "código " + rodando.exitValue() : mensagem));
            }
        } catch (IOException e) {
            throw new IllegalStateException("Não consegui rodar o " + nome + ": " + e.getMessage());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("O " + nome + " foi interrompido.");
        } finally {
            if (saida != null) {
                saida.toFile().delete();
            }
        }
    }

    /** O instalador do Windows nao poe o pg_dump no PATH: procura tambem em Program Files. */
    private String programa(String programa) {
        boolean windows = System.getProperty("os.name", "").startsWith("Windows");
        String nome = windows ? programa + ".exe" : programa;
        if (!caminhoInformado.isBlank()) {
            // O caminho informado e o do pg_dump; os outros programas ficam na mesma pasta.
            Path pasta = Paths.get(caminhoInformado).getParent();
            return programa.equals("pg_dump") ? caminhoInformado
                    : pasta == null ? nome : pasta.resolve(nome).toString();
        }
        boolean noPath = Arrays.stream(System.getenv().getOrDefault("PATH", "").split(File.pathSeparator))
                .filter(pasta -> !pasta.isBlank())
                .anyMatch(pasta -> new File(pasta, nome).isFile());
        if (noPath) {
            return nome;
        }
        List<Path> instalados = new ArrayList<>();
        Path raiz = Paths.get("C:\\Program Files\\PostgreSQL");
        if (windows && Files.isDirectory(raiz)) {
            try (DirectoryStream<Path> versoes = Files.newDirectoryStream(raiz)) {
                for (Path versao : versoes) {
                    Path achado = versao.resolve("bin").resolve(nome);
                    if (Files.isRegularFile(achado)) {
                        instalados.add(achado);
                    }
                }
            } catch (IOException e) {
                // Sem permissao de listar: cai na mensagem abaixo.
            }
        }
        return instalados.stream()
                .max(Comparator.comparingDouble((Path p) -> versao(p.getParent().getParent())))
                .map(Path::toString)
                .orElseThrow(() -> new IllegalStateException("Não achei o " + programa + ". Ele vem com o PostgreSQL: "
                        + "ponha a pasta bin da instalação no PATH."));
    }

    private static double versao(Path pasta) {
        try {
            return Double.parseDouble(pasta.getFileName().toString());
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
