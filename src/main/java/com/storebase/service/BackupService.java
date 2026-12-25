package com.storebase.service;

import com.storebase.backup.ProgramaBackup;
import com.storebase.model.Backup;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.repository.BackupRepository;
import com.storebase.util.TextoUtil;
import net.lingala.zip4j.ZipFile;
import net.lingala.zip4j.model.ZipParameters;
import net.lingala.zip4j.model.enums.AesKeyStrength;
import net.lingala.zip4j.model.enums.EncryptionMethod;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Backup nos dias e na hora escolhidos. So roda com o servidor ligado: se ele estava desligado na hora marcada, sai
 * um pouco depois de ligar. Falha e atraso aparecem no Dashboard do administrador.
 */
@Service
public class BackupService {

    private static final Logger log = LoggerFactory.getLogger(BackupService.class);
    /** So os arquivos com este comeco sao apagados: os do scripts\backup.ps1 ficam. */
    private static final String PREFIXO = "storebase-auto-";
    private static final String SUFIXO = ".backup";
    private static final DateTimeFormatter CARIMBO = DateTimeFormatter.ofPattern("yyyy-MM-dd-HHmmss");
    private static final Duration NOVA_TENTATIVA = Duration.ofMinutes(30);
    /** Quanto depois da hora marcada a falta do backup vira aviso. */
    private static final Duration TOLERANCIA = Duration.ofHours(1);
    private static final int TAMANHO_PASTA = 500;
    private static final int TAMANHO_ERRO = 500;
    private static final int HISTORICO = 10;

    @Autowired
    private BackupRepository repository;

    @Autowired
    private ProgramaBackup programa;

    @Autowired
    private AuditoriaService auditoria;

    @Autowired
    private ChaveChat chave;

    private static final String CONTEXTO_CIFRA = "backup-copia";

    @Value("${storebase.backup.pasta:backups}")
    private String pastaPadrao;

    private final AtomicBoolean rodando = new AtomicBoolean();

    public Backup.Situacao situacao() {
        return situacao(LocalDateTime.now());
    }

    Backup.Situacao situacao(LocalDateTime agora) {
        Optional<BackupRepository.Gravada> gravada = repository.buscar();
        Backup.Configuracao configuracao = gravada.map(BackupRepository.Gravada::configuracao)
                .orElse(Backup.Configuracao.PADRAO);
        List<Backup.Execucao> execucoes = repository.ultimas(HISTORICO);
        LocalDateTime ultimoSucesso = repository.ultimoSucesso().map(Backup.Execucao::inicio).orElse(null);
        Backup.Estado estado = Backup.Estado.DESLIGADO;
        if (configuracao.ligado()) {
            LocalDateTime cobrado = ultimoHorario(configuracao, agora.minus(TOLERANCIA));
            boolean atrasado = cobrado != null && !cobrado.isBefore(gravada.get().ligadoEm())
                    && (ultimoSucesso == null || ultimoSucesso.isBefore(cobrado));
            estado = !execucoes.isEmpty() && !execucoes.get(0).sucesso() ? Backup.Estado.FALHOU
                    : atrasado ? Backup.Estado.ATRASADO
                    : !execucoes.isEmpty() && execucoes.get(0).copiaErro() != null ? Backup.Estado.COPIA_FALHOU
                    : Backup.Estado.EM_DIA;
        }
        BackupRepository.Copia copia = repository.copia();
        return new Backup.Situacao(configuracao, estado, resolver(configuracao.pasta()).toString(), ultimoSucesso,
                configuracao.ligado() ? proximoHorario(configuracao, agora) : null, rodando.get(), execucoes,
                new Backup.Copia(copia.pasta(), copia.senha() != null));
    }

    /**
     * @param senha        nova senha da copia; vazia mantem a gravada
     * @param removerSenha a copia passa a sair sem senha
     */
    @Transactional
    public void salvarCopia(String pasta, String senha, boolean removerSenha) {
        String escolhida = pasta == null ? "" : pasta.strip();
        if (escolhida.length() > TAMANHO_PASTA) {
            throw new IllegalArgumentException("O caminho da pasta é grande demais.");
        }
        byte[] cifrada = removerSenha ? null : repository.copia().senha();
        if (senha != null && !senha.isBlank()) {
            if (senha.length() < 8 || senha.length() > 100) {
                throw new IllegalArgumentException("A senha da cópia deve ter de 8 a 100 caracteres.");
            }
            cifrada = chave.cifrar(senha, CONTEXTO_CIFRA);
        }
        if (!escolhida.isEmpty()) {
            Path destino = conferirPastaDaCopia(escolhida);
            String principal = repository.buscar().map(g -> g.configuracao().pasta()).orElse("");
            if (destino.equals(resolver(principal))) {
                throw new IllegalArgumentException("A cópia precisa ir para uma pasta diferente da do backup.");
            }
        }
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.CONFIGURACAO_BACKUP, 1);
        repository.salvarCopia(escolhida, cifrada);
        auditoria.registrar(antes);
    }

    /** A pasta tem de existir: com o programa do Drive fechado, criar outra esconderia que nada esta subindo. */
    private Path conferirPastaDaCopia(String pasta) {
        Path destino = resolver(pasta);
        if (!Files.isDirectory(destino) || !Files.isWritable(destino)) {
            throw new IllegalArgumentException("A pasta " + destino + " não existe ou não aceita gravação. "
                    + "Confira se o Google Drive está aberto no computador.");
        }
        return destino;
    }

    /** O backup ja esta salvo: a falha da copia fica registrada e nao o desfaz. */
    private void copiar(int execucao, Path arquivo, int manter) {
        BackupRepository.Copia copia = repository.copia();
        if (copia.pasta().isBlank()) {
            return;
        }
        Path parcial = null;
        try {
            Path pasta = conferirPastaDaCopia(copia.pasta());
            boolean comSenha = copia.senha() != null;
            Path destino = pasta.resolve(arquivo.getFileName() + (comSenha ? ".zip" : ""));
            parcial = pasta.resolve(destino.getFileName() + ".parcial");
            Files.deleteIfExists(parcial);
            if (comSenha) {
                compactar(arquivo, parcial, chave.decifrar(copia.senha(), CONTEXTO_CIFRA).orElseThrow(
                        () -> new IllegalStateException("A senha da cópia foi gravada com outra chave. "
                                + "Digite a senha de novo.")));
            } else {
                Files.copy(arquivo, parcial);
            }
            Files.move(parcial, destino, StandardCopyOption.REPLACE_EXISTING);
            repository.registrarCopia(execucao, destino.toString(), null);
            apagarAntigos(pasta, manter, PREFIXO + "*" + SUFIXO + "{,.zip}");
        } catch (IOException | RuntimeException e) {
            String erro = "Cópia não gravada: " + e.getMessage();
            log.warn(erro);
            apagar(parcial);
            repository.registrarCopia(execucao, null,
                    erro.length() > TAMANHO_ERRO ? erro.substring(0, TAMANHO_ERRO) : erro);
        }
    }

    /** Zip com AES-256, que o 7-Zip abre. */
    private static void compactar(Path origem, Path destino, String senha) throws IOException {
        ZipParameters parametros = new ZipParameters();
        parametros.setEncryptFiles(true);
        parametros.setEncryptionMethod(EncryptionMethod.AES);
        parametros.setAesKeyStrength(AesKeyStrength.KEY_STRENGTH_256);
        try (ZipFile zip = new ZipFile(destino.toFile(), senha.toCharArray())) {
            zip.addFile(origem.toFile(), parametros);
        }
    }

    @Transactional
    public void salvar(Backup.Configuracao nova) {
        if (nova == null || nova.hora() == null) {
            throw new IllegalArgumentException("Informe a hora do backup.");
        }
        if (nova.dias() == null || nova.dias().isEmpty()) {
            throw new IllegalArgumentException("Escolha ao menos um dia da semana.");
        }
        if (nova.manter() < 1 || nova.manter() > 365) {
            throw new IllegalArgumentException("Guarde de 1 a 365 backups.");
        }
        String pasta = nova.pasta() == null ? "" : nova.pasta().strip();
        if (pasta.length() > TAMANHO_PASTA) {
            throw new IllegalArgumentException("O caminho da pasta é grande demais.");
        }
        Backup.Configuracao conferida = new Backup.Configuracao(nova.ligado(),
                nova.dias().stream().distinct().sorted().toList(), nova.hora().withSecond(0).withNano(0), pasta,
                nova.manter());
        if (conferida.ligado()) {
            prepararPasta(resolver(pasta));
        }
        // Mudar o dia, a hora ou ligar comeca a cobrar os horarios de agora: os anteriores nao contam como atraso.
        LocalDateTime ligadoEm = null;
        if (conferida.ligado()) {
            ligadoEm = repository.buscar()
                    .filter(antes -> antes.ligadoEm() != null
                            && antes.configuracao().hora().equals(conferida.hora())
                            && antes.configuracao().dias().equals(conferida.dias()))
                    .map(BackupRepository.Gravada::ligadoEm)
                    .orElseGet(LocalDateTime::now);
        }
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.CONFIGURACAO_BACKUP, 1);
        repository.salvar(conferida, ligadoEm);
        auditoria.registrar(antes);
    }

    /** Pelo botao "Fazer backup agora". A falha fica registrada e volta como mensagem. */
    public Backup.Situacao rodarAgora(int funcionarioId) {
        String erro = executar(false, funcionarioId, LocalDateTime.now());
        if (erro != null) {
            throw new IllegalArgumentException(erro);
        }
        return situacao();
    }

    /** Um backup novo para o teste de restauracao. A falha volta como mensagem. */
    void fazerParaTeste(boolean automatico, Integer funcionarioId) {
        String erro = executar(automatico, funcionarioId, LocalDateTime.now());
        if (erro != null) {
            throw new IllegalStateException("Não consegui fazer o backup para testar: " + erro);
        }
    }

    @Scheduled(initialDelayString = "PT1M", fixedDelayString = "PT5M")
    public void verificar() {
        try {
            verificar(LocalDateTime.now());
        } catch (RuntimeException e) {
            log.warn("Falha ao conferir o backup automático: {}", e.getMessage());
        }
    }

    void verificar(LocalDateTime agora) {
        Optional<BackupRepository.Gravada> gravada = repository.buscar()
                .filter(g -> g.configuracao().ligado());
        if (gravada.isEmpty() || rodando.get()) {
            return;
        }
        LocalDateTime marcado = ultimoHorario(gravada.get().configuracao(), agora);
        if (marcado == null || marcado.isBefore(gravada.get().ligadoEm())) {
            return;
        }
        if (repository.ultimoSucesso().map(ultimo -> !ultimo.inicio().isBefore(marcado)).orElse(false)) {
            return;
        }
        // Depois de uma falha, espera um pouco para nao repetir o erro a cada cinco minutos.
        List<Backup.Execucao> ultima = repository.ultimas(1);
        if (!ultima.isEmpty() && !ultima.get(0).sucesso() && !ultima.get(0).inicio().isBefore(marcado)
                && Duration.between(ultima.get(0).inicio(), agora).compareTo(NOVA_TENTATIVA) < 0) {
            return;
        }
        executar(true, null, agora);
    }

    /** @return a mensagem da falha, ou nulo quando deu certo */
    private String executar(boolean automatico, Integer funcionarioId, LocalDateTime inicio) {
        if (!rodando.compareAndSet(false, true)) {
            throw new IllegalArgumentException("Já há um backup sendo feito. Espere terminar.");
        }
        Path parcial = null;
        try {
            Backup.Configuracao configuracao = repository.buscar().map(BackupRepository.Gravada::configuracao)
                    .orElse(Backup.Configuracao.PADRAO);
            Path pasta = resolver(configuracao.pasta());
            prepararPasta(pasta);
            Path arquivo = pasta.resolve(PREFIXO + CARIMBO.format(inicio) + SUFIXO);
            parcial = pasta.resolve(arquivo.getFileName() + ".parcial");
            Map<String, String> impressao = programa.gerar(parcial);
            // So ganha o nome final inteiro: um arquivo pela metade passaria por backup bom.
            Files.move(parcial, arquivo, StandardCopyOption.REPLACE_EXISTING);
            int execucao = repository.registrar(inicio, LocalDateTime.now(), true, automatico, arquivo.toString(),
                    Files.size(arquivo), null, funcionarioId);
            if (impressao != null && !impressao.isEmpty()) {
                repository.registrarImpressao(execucao, impressao);
            }
            apagarAntigos(pasta, configuracao.manter(), PREFIXO + "*" + SUFIXO);
            copiar(execucao, arquivo, configuracao.manter());
            return null;
        } catch (IOException | RuntimeException e) {
            String erro = e instanceof IOException ? "Não foi possível gravar o arquivo: " + e : e.getMessage();
            erro = erro == null ? e.toString() : erro;
            erro = erro.length() > TAMANHO_ERRO ? erro.substring(0, TAMANHO_ERRO) : erro;
            log.warn("Backup não gerado: {}", erro);
            apagar(parcial);
            repository.registrar(inicio, LocalDateTime.now(), false, automatico, null, null, erro, funcionarioId);
            return erro;
        } finally {
            rodando.set(false);
        }
    }

    private Path resolver(String pasta) {
        try {
            String escolhida = TextoUtil.limitar(pasta, TAMANHO_PASTA);
            return Paths.get(escolhida == null ? pastaPadrao : escolhida).toAbsolutePath().normalize();
        } catch (InvalidPathException e) {
            throw new IllegalArgumentException("Caminho de pasta inválido.");
        }
    }

    private static void prepararPasta(Path pasta) {
        try {
            Files.createDirectories(pasta);
        } catch (IOException e) {
            throw new IllegalArgumentException("Não foi possível usar a pasta " + pasta
                    + ". Confira se o caminho existe e se o sistema pode gravar nele.");
        }
        if (!Files.isWritable(pasta)) {
            throw new IllegalArgumentException("O sistema não pode gravar na pasta " + pasta + ".");
        }
    }

    /** O nome tem a data e a hora, entao a ordem do nome e a ordem de criacao. */
    private static void apagarAntigos(Path pasta, int manter, String padrao) {
        List<Path> arquivos = new ArrayList<>();
        try (DirectoryStream<Path> nomes = Files.newDirectoryStream(pasta, padrao)) {
            nomes.forEach(arquivos::add);
        } catch (IOException e) {
            log.warn("Não foi possível apagar os backups antigos: {}", e.getMessage());
            return;
        }
        arquivos.sort(Comparator.comparing((Path p) -> p.getFileName().toString()).reversed());
        arquivos.stream().skip(manter).forEach(BackupService::apagar);
    }

    private static void apagar(Path arquivo) {
        if (arquivo == null) {
            return;
        }
        try {
            Files.deleteIfExists(arquivo);
        } catch (IOException e) {
            log.warn("Não foi possível apagar {}: {}", arquivo, e.getMessage());
        }
    }

    /** A hora marcada mais recente que ja passou, olhando ate uma semana para tras. */
    static LocalDateTime ultimoHorario(Backup.Configuracao configuracao, LocalDateTime agora) {
        for (int volta = 0; volta <= 7; volta++) {
            LocalDate dia = agora.toLocalDate().minusDays(volta);
            LocalDateTime marcado = dia.atTime(configuracao.hora());
            if (configuracao.dias().contains(dia.getDayOfWeek()) && !marcado.isAfter(agora)) {
                return marcado;
            }
        }
        return null;
    }

    static LocalDateTime proximoHorario(Backup.Configuracao configuracao, LocalDateTime agora) {
        for (int frente = 0; frente <= 7; frente++) {
            LocalDate dia = agora.toLocalDate().plusDays(frente);
            LocalDateTime marcado = dia.atTime(configuracao.hora());
            if (configuracao.dias().contains(dia.getDayOfWeek()) && marcado.isAfter(agora)) {
                return marcado;
            }
        }
        return null;
    }
}
