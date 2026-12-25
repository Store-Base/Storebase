package com.storebase.service;

import com.storebase.backup.ProgramaRestauracao;
import com.storebase.model.TesteRestauracao;
import com.storebase.repository.BackupRepository;
import com.storebase.repository.TesteRestauracaoRepository;
import net.lingala.zip4j.ZipFile;
import net.lingala.zip4j.model.FileHeader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeSet;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Prova que o backup volta: restaura o arquivo num banco a parte, compara com o que havia no banco quando ele foi
 * feito e apaga o banco de teste. O banco em uso nao e tocado. Pelo botao ou uma vez por mes.
 */
@Service
public class TesteRestauracaoService {

    private static final Logger log = LoggerFactory.getLogger(TesteRestauracaoService.class);
    /** Mais velho que isto, o teste faz um backup novo antes. */
    private static final int DIAS_DO_BACKUP = 7;
    private static final int HISTORICO = 10;
    private static final String CONTEXTO_CIFRA = "backup-copia";

    @Autowired
    private TesteRestauracaoRepository repository;
    @Autowired
    private BackupRepository backups;
    @Autowired
    private BackupService backupService;
    @Autowired
    private ProgramaRestauracao restauracao;
    @Autowired
    private ChaveChat chave;

    private final AtomicBoolean rodando = new AtomicBoolean();

    public TesteRestauracao.Situacao situacao() {
        return new TesteRestauracao.Situacao(repository.mensal(), rodando.get(), repository.ultimas(HISTORICO));
    }

    public void salvar(boolean mensal) {
        repository.salvarMensal(mensal);
    }

    /** O resultado fica registrado, dando certo ou nao. */
    public TesteRestauracao.Situacao testar(boolean automatico, Integer funcionarioId) {
        if (!rodando.compareAndSet(false, true)) {
            throw new IllegalArgumentException("Já há um teste em andamento. Espere terminar.");
        }
        try {
            executar(automatico, funcionarioId);
        } finally {
            rodando.set(false);
        }
        return situacao();
    }

    private void executar(boolean automatico, Integer funcionarioId) {
        LocalDateTime inicio = LocalDateTime.now();
        BackupRepository.Testavel testado = null;
        try {
            testado = escolher(automatico, funcionarioId);
            Path arquivo = Path.of(testado.arquivo());
            Map<String, String> restaurado = restauracao.restaurar(arquivo);
            List<String> diferentes = comparar(testado.impressao(), restaurado);
            long linhas = restaurado.values().stream()
                    .mapToLong(v -> Long.parseLong(v.substring(0, v.indexOf(':')))).sum();
            boolean sucesso = diferentes.isEmpty() && !restaurado.isEmpty();
            String detalhe = sucesso ? "Restaurado num banco separado; todas as tabelas conferem com o momento do "
                    + "backup." : "Não conferem: " + String.join(", ", diferentes);
            if (testado.copia() != null) {
                String problema = conferirCopia(arquivo, Path.of(testado.copia()));
                sucesso = sucesso && problema == null;
                detalhe += problema == null ? " A segunda cópia abre e é igual ao original." : " " + problema;
            }
            repository.registrar(inicio, LocalDateTime.now(), sucesso, automatico, testado.arquivo(),
                    testado.inicio(), restaurado.size(), linhas, detalhe, funcionarioId);
        } catch (RuntimeException e) {
            String erro = e.getMessage() == null ? e.toString() : e.getMessage();
            log.warn("Teste de restauração falhou: {}", erro);
            repository.registrar(inicio, LocalDateTime.now(), false, automatico,
                    testado == null ? null : testado.arquivo(), testado == null ? null : testado.inicio(), null, null,
                    erro, funcionarioId);
        }
    }

    /** O ultimo backup que da para comparar; sem um recente, faz um agora. */
    private BackupRepository.Testavel escolher(boolean automatico, Integer funcionarioId) {
        Optional<BackupRepository.Testavel> ultimo = backups.ultimoTestavel()
                .filter(t -> Files.isRegularFile(Path.of(t.arquivo())))
                .filter(t -> t.inicio().isAfter(LocalDateTime.now().minusDays(DIAS_DO_BACKUP)));
        if (ultimo.isPresent()) {
            return ultimo.get();
        }
        backupService.fazerParaTeste(automatico, funcionarioId);
        return backups.ultimoTestavel().orElseThrow(() -> new IllegalStateException(
                "O backup foi feito, mas sem o resumo das tabelas para comparar. Veja o registro do sistema."));
    }

    static List<String> comparar(Map<String, String> original, Map<String, String> restaurado) {
        TreeSet<String> tabelas = new TreeSet<>(original.keySet());
        tabelas.addAll(restaurado.keySet());
        List<String> diferentes = new ArrayList<>();
        for (String tabela : tabelas) {
            String antes = original.get(tabela);
            String depois = restaurado.get(tabela);
            if (antes == null || !antes.equals(depois)) {
                diferentes.add(tabela + " (" + linhas(antes) + " no backup, " + linhas(depois) + " restauradas)");
            }
        }
        return diferentes;
    }

    private static String linhas(String impressao) {
        return impressao == null ? "nada" : impressao.substring(0, impressao.indexOf(':')) + " linhas";
    }

    /** @return o problema da segunda copia, ou nulo */
    private String conferirCopia(Path original, Path copia) {
        if (!Files.isRegularFile(copia)) {
            return "A segunda cópia não está mais em " + copia + ".";
        }
        try {
            String esperado;
            try (InputStream entrada = Files.newInputStream(original)) {
                esperado = resumir(entrada);
            }
            if (!copia.toString().endsWith(".zip")) {
                try (InputStream entrada = Files.newInputStream(copia)) {
                    return resumir(entrada).equals(esperado) ? null : "A segunda cópia é diferente do original.";
                }
            }
            byte[] cifrada = backups.copia().senha();
            String senha = cifrada == null ? null : chave.decifrar(cifrada, CONTEXTO_CIFRA).orElse(null);
            if (senha == null) {
                return "A segunda cópia tem senha e o sistema não tem mais essa senha.";
            }
            try (ZipFile zip = new ZipFile(copia.toFile(), senha.toCharArray())) {
                FileHeader dentro = zip.getFileHeaders().get(0);
                try (InputStream entrada = zip.getInputStream(dentro)) {
                    return resumir(entrada).equals(esperado) ? null : "A segunda cópia é diferente do original.";
                }
            }
        } catch (IOException | RuntimeException e) {
            return "A segunda cópia não abriu: " + e.getMessage();
        }
    }

    private static String resumir(InputStream entrada) throws IOException {
        try {
            MessageDigest resumo = MessageDigest.getInstance("SHA-256");
            new DigestInputStream(entrada, resumo).transferTo(java.io.OutputStream.nullOutputStream());
            return java.util.HexFormat.of().formatHex(resumo.digest());
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    @Scheduled(initialDelayString = "PT10M", fixedDelayString = "PT1H")
    public void verificar() {
        try {
            if (repository.mensal() && !rodando.get() && repository.ultimas(1).stream()
                    .noneMatch(t -> t.inicio().isAfter(LocalDateTime.now().minusDays(30)))) {
                testar(true, null);
            }
        } catch (RuntimeException e) {
            log.warn("Falha no teste mensal de restauração: {}", e.getMessage());
        }
    }
}
