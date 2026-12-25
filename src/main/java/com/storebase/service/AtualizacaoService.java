package com.storebase.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Atualizar pelo proprio sistema: so existe na instalacao pelos scripts do Windows. Aqui se mostra o que mudou na
 * versao publicada e se chama o scripts/atualizar.ps1, que faz o backup, troca a versao e volta atras se falhar.
 */
@Service
public class AtualizacaoService {

    private static final Logger log = LoggerFactory.getLogger(AtualizacaoService.class);
    private static final Pattern VERSAO = Pattern.compile("(?m)^## \\[v([0-9.]+)]");
    /** Depois disso, uma atualizacao sem resposta e dada como interrompida. */
    private static final Duration LIMITE = Duration.ofMinutes(40);

    /**
     * @param motivo    por que nao da para atualizar por aqui, ou nulo
     * @param novidades o que o registro de mudancas diz das versoes novas
     */
    public record Situacao(boolean disponivel, String motivo, String versaoAtual, String versaoNova, int mudancas,
                           String novidades, Resultado resultado) {
    }

    /** O que o script gravou. @param situacao ANDANDO, ATUALIZADO, VOLTOU ou FALHOU */
    public record Resultado(String situacao, String mensagem, String quando) {
    }

    @Autowired
    private ObjectMapper json;

    @Value("${storebase.front.dir:}")
    private String frontDir;

    @Value("${storebase.atualizacao.pasta:.}")
    private String pasta;

    private Instant pedida;

    private Path projeto() {
        return Path.of(pasta).toAbsolutePath().normalize();
    }

    private String indisponivel() {
        if (!System.getProperty("os.name", "").startsWith("Windows")) {
            return "A atualização pelo sistema só funciona no Windows, instalado pelos scripts.";
        }
        if (frontDir.isBlank()) {
            return "Este servidor não foi ligado pelo scripts\\iniciar.ps1.";
        }
        if (!Files.isDirectory(projeto().resolve(".git"))
                || !Files.isRegularFile(projeto().resolve("scripts/atualizar.ps1"))) {
            return "Não achei o projeto baixado pelo Git na pasta em que o sistema está rodando.";
        }
        return null;
    }

    /** @param procurar pergunta ao repositorio se ha versao nova; sem isso, vale o que ja foi baixado */
    public Situacao situacao(boolean procurar) {
        String motivo = indisponivel();
        String atual = versao(ler(projeto().resolve("CHANGELOG.md")));
        Resultado resultado = resultado();
        if (motivo != null) {
            return new Situacao(false, motivo, atual, null, 0, "", resultado);
        }
        if (procurar) {
            git("fetch", "--quiet", "origin", "main");
        }
        int mudancas = Integer.parseInt(git("rev-list", "--count", "HEAD..origin/main").strip());
        if (mudancas == 0) {
            return new Situacao(true, null, atual, null, 0, "", resultado);
        }
        String novo = git("show", "origin/main:CHANGELOG.md");
        return new Situacao(true, null, atual, versao(novo), mudancas, secoesNovas(novo, atual), resultado);
    }

    public synchronized void atualizar() {
        String motivo = indisponivel();
        if (motivo != null) {
            throw new IllegalArgumentException(motivo);
        }
        if (pedida != null && Duration.between(pedida, Instant.now()).compareTo(LIMITE) < 0
                && (resultado() == null || "ANDANDO".equals(resultado().situacao()))) {
            throw new IllegalArgumentException("A atualização já foi pedida. Aguarde.");
        }
        if (situacao(true).mudancas() == 0) {
            throw new IllegalArgumentException("O sistema já está na versão publicada.");
        }
        if (!git("status", "--porcelain", "--untracked-files=no").isBlank()) {
            throw new IllegalArgumentException("Há arquivos do sistema alterados neste computador. "
                    + "A atualização por aqui não mexe neles: atualize à mão.");
        }
        try {
            Files.deleteIfExists(arquivoDoResultado());
            // Start-Process solta o script: ele continua depois que este servidor for parado.
            new ProcessBuilder("powershell.exe", "-NoProfile", "-Command", "Start-Process powershell.exe "
                    + "-WindowStyle Hidden -ArgumentList '-NoProfile -ExecutionPolicy Bypass -File "
                    + "scripts\\atualizar.ps1'").directory(projeto().toFile()).inheritIO().start();
            pedida = Instant.now();
        } catch (IOException e) {
            log.error("Não consegui iniciar a atualização", e);
            throw new IllegalArgumentException("Não consegui iniciar o script de atualização. Veja o registro.");
        }
    }

    private Path arquivoDoResultado() {
        return projeto().resolve("logs/atualizacao.json");
    }

    Resultado resultado() {
        String texto = ler(arquivoDoResultado()).replace("\uFEFF", "").strip();
        if (texto.isEmpty()) {
            return null;
        }
        try {
            Map<String, String> campos = json.readValue(texto, new TypeReference<Map<String, String>>() { });
            return new Resultado(campos.get("situacao"), campos.get("mensagem"), campos.get("quando"));
        } catch (RuntimeException e) {
            return null; // o script esta escrevendo agora
        }
    }

    private static String ler(Path arquivo) {
        try {
            return Files.isRegularFile(arquivo) ? Files.readString(arquivo) : "";
        } catch (IOException e) {
            return "";
        }
    }

    static String versao(String changelog) {
        Matcher m = VERSAO.matcher(changelog);
        return m.find() ? m.group(1) : null;
    }

    /** As secoes acima da versao instalada. */
    static String secoesNovas(String changelog, String atual) {
        Matcher m = VERSAO.matcher(changelog);
        int inicio = -1;
        while (m.find()) {
            if (inicio < 0) {
                inicio = m.start();
            }
            if (m.group(1).equals(atual)) {
                return changelog.substring(inicio, m.start()).strip();
            }
        }
        return inicio < 0 ? "" : changelog.substring(inicio).strip();
    }

    private String git(String... argumentos) {
        List<String> comando = new ArrayList<>(List.of("git"));
        comando.addAll(Arrays.asList(argumentos));
        try {
            Path saida = Files.createTempFile("storebase-git", ".txt");
            try {
                ProcessBuilder construtor = new ProcessBuilder(comando).directory(projeto().toFile())
                        .redirectErrorStream(true).redirectOutput(saida.toFile());
                construtor.environment().put("GIT_TERMINAL_PROMPT", "0");
                Process processo = construtor.start();
                if (!processo.waitFor(60, TimeUnit.SECONDS)) {
                    processo.destroyForcibly();
                    throw new IllegalArgumentException("O Git demorou demais para responder.");
                }
                String texto = Files.readString(saida, StandardCharsets.UTF_8);
                if (processo.exitValue() != 0) {
                    log.warn("git {} falhou: {}", argumentos[0], texto);
                    throw new IllegalArgumentException("Não consegui consultar as versões. Confira a internet "
                            + "e se o Git está instalado.");
                }
                return texto;
            } finally {
                Files.deleteIfExists(saida);
            }
        } catch (IOException e) {
            log.warn("Não consegui rodar o git: {}", e.getMessage());
            throw new IllegalArgumentException("Não achei o Git neste computador.");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalArgumentException("A consulta foi interrompida.");
        }
    }
}
