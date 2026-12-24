package com.storebase.backup;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.io.File;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Chama o pg_dump, que vem com o PostgreSQL, com o mesmo banco, usuario e senha do sistema. O formato e o mesmo do
 * scripts\backup.ps1: a restauracao do README vale para os dois.
 */
@Component
public class ProgramaBackup {

    private static final Pattern URL = Pattern.compile("^jdbc:postgresql://([^:/?]+)(?::(\\d+))?/([^?]+)");
    private static final long MINUTOS_NO_MAXIMO = 30;

    /** Lido so na hora do backup: os testes sem banco sobem sem as variaveis DB_*. */
    @Autowired
    private Environment ambiente;

    /** Para quem instalou o PostgreSQL num lugar fora do comum. */
    @Value("${storebase.backup.pg-dump:}")
    private String caminhoInformado;

    /** Grava o banco inteiro no destino. A mensagem da falha e a que aparece para o administrador. */
    public void gerar(Path destino) {
        Matcher partes = URL.matcher(ambiente.getRequiredProperty("spring.datasource.url"));
        if (!partes.find()) {
            throw new IllegalStateException("DB_URL precisa ter o formato jdbc:postgresql://servidor:porta/banco.");
        }
        ProcessBuilder processo = new ProcessBuilder(programa(), "--host", partes.group(1), "--port",
                partes.group(2) == null ? "5432" : partes.group(2), "--username",
                ambiente.getRequiredProperty("spring.datasource.username"), "--no-password",
                "--format", "custom", "--file", destino.toString(), partes.group(3));
        processo.environment().put("PGPASSWORD", ambiente.getRequiredProperty("spring.datasource.password"));
        Path saida = null;
        try {
            saida = Files.createTempFile("pg_dump", ".log");
            processo.redirectErrorStream(true).redirectOutput(saida.toFile());
            Process rodando = processo.start();
            if (!rodando.waitFor(MINUTOS_NO_MAXIMO, TimeUnit.MINUTES)) {
                rodando.destroyForcibly();
                throw new IllegalStateException("O pg_dump passou de " + MINUTOS_NO_MAXIMO
                        + " minutos e foi interrompido.");
            }
            if (rodando.exitValue() != 0) {
                String mensagem = new String(Files.readAllBytes(saida), Charset.defaultCharset()).strip();
                throw new IllegalStateException("O pg_dump falhou: "
                        + (mensagem.isEmpty() ? "código " + rodando.exitValue() : mensagem));
            }
        } catch (IOException e) {
            throw new IllegalStateException("Não consegui rodar o pg_dump: " + e.getMessage());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("O backup foi interrompido.");
        } finally {
            if (saida != null) {
                saida.toFile().delete();
            }
        }
    }

    /** O instalador do Windows nao poe o pg_dump no PATH: procura tambem em Program Files. */
    private String programa() {
        if (!caminhoInformado.isBlank()) {
            return caminhoInformado;
        }
        boolean windows = System.getProperty("os.name", "").startsWith("Windows");
        String nome = windows ? "pg_dump.exe" : "pg_dump";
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
                    Path programa = versao.resolve("bin").resolve(nome);
                    if (Files.isRegularFile(programa)) {
                        instalados.add(programa);
                    }
                }
            } catch (IOException e) {
                // Sem permissao de listar: cai na mensagem abaixo.
            }
        }
        return instalados.stream()
                .max(Comparator.comparingDouble((Path p) -> versao(p.getParent().getParent())))
                .map(Path::toString)
                .orElseThrow(() -> new IllegalStateException("Não achei o pg_dump. Ele vem com o PostgreSQL: "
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
