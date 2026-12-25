package com.storebase.service;

import com.storebase.model.Backup;
import com.storebase.model.TesteRestauracao;
import com.storebase.repository.SaudeRepository;
import com.storebase.repository.SaudeRepository.Integracao;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.nio.file.FileStore;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Saude do sistema: disco, backup, banco e integracoes, cada um com sinal verde, amarelo ou vermelho. */
@Service
public class SaudeService {

    private static final Logger log = LoggerFactory.getLogger(SaudeService.class);
    private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy 'às' HH:mm");
    private static final long GB = 1L << 30;

    public enum Sinal { VERDE, AMARELO, VERMELHO }

    /** @param caminho tela onde se resolve, ou nulo */
    public record Item(String nome, Sinal sinal, String detalhe, String caminho) {
    }

    public record Situacao(Sinal geral, List<Item> itens) {
    }

    @Autowired
    private SaudeRepository repository;

    @Autowired
    private BackupService backupService;

    @Autowired
    private TesteRestauracaoService testeService;

    public Situacao situacao() {
        List<Item> itens = new ArrayList<>();
        Backup.Situacao backup = backupService.situacao();
        itens.add(banco());
        itens.add(disco(Path.of(backup.pasta())));
        itens.add(backup(backup));
        itens.add(restauracao());
        itens.addAll(integracoes());
        itens.add(servidor());
        Sinal geral = itens.stream().map(Item::sinal).max(Enum::compareTo).orElse(Sinal.VERDE);
        return new Situacao(geral, itens);
    }

    private Item banco() {
        try {
            long inicio = System.nanoTime();
            String tamanho = repository.tamanhoDoBanco();
            long ms = (System.nanoTime() - inicio) / 1_000_000;
            return new Item("Banco de dados", ms > 2000 ? Sinal.AMARELO : Sinal.VERDE,
                    "Respondeu em " + ms + " ms. Ocupa " + tamanho + ".", null);
        } catch (RuntimeException e) {
            log.warn("Saúde: banco não respondeu: {}", e.getMessage());
            return new Item("Banco de dados", Sinal.VERMELHO, "Não respondeu.", null);
        }
    }

    private Item disco(Path pasta) {
        try {
            // A pasta do backup pode ainda nao existir: vale o disco do primeiro pai que existe.
            Path existente = pasta.toAbsolutePath();
            while (existente != null && !Files.exists(existente)) {
                existente = existente.getParent();
            }
            FileStore disco = Files.getFileStore(existente == null ? Path.of("").toAbsolutePath() : existente);
            long livre = disco.getUsableSpace();
            long total = disco.getTotalSpace();
            return new Item("Espaço em disco", sinalDoDisco(livre, total),
                    String.format(new Locale("pt", "BR"), "%.1f GB livres de %.1f GB, no disco dos backups.",
                            (double) livre / GB, (double) total / GB), null);
        } catch (IOException e) {
            return new Item("Espaço em disco", Sinal.AMARELO, "Não consegui ler o disco.", null);
        }
    }

    static Sinal sinalDoDisco(long livre, long total) {
        if (livre < 2 * GB) {
            return Sinal.VERMELHO;
        }
        return livre < 10 * GB && livre < total / 5 ? Sinal.AMARELO : Sinal.VERDE;
    }

    private static Item backup(Backup.Situacao b) {
        String ultimo = b.ultimoSucesso() == null ? "Ainda não há backup feito pelo sistema."
                : "Último em " + b.ultimoSucesso().format(DATA) + ".";
        Sinal sinal = switch (b.estado()) {
            case EM_DIA -> Sinal.VERDE;
            case FALHOU -> Sinal.VERMELHO;
            case DESLIGADO, ATRASADO, COPIA_FALHOU -> Sinal.AMARELO;
        };
        String estado = switch (b.estado()) {
            case EM_DIA -> "Em dia. ";
            case FALHOU -> "A última tentativa falhou. ";
            case ATRASADO -> "Atrasado. ";
            case COPIA_FALHOU -> "Feito, mas a segunda cópia falhou. ";
            case DESLIGADO -> "O backup automático está desligado. ";
        };
        return new Item("Backup", sinal, estado + ultimo, "/backup");
    }

    private Item restauracao() {
        List<TesteRestauracao.Execucao> execucoes = testeService.situacao().execucoes();
        if (execucoes.isEmpty()) {
            return new Item("Teste de restauração", Sinal.AMARELO, "O backup nunca foi testado.", "/backup");
        }
        TesteRestauracao.Execucao ultima = execucoes.get(0);
        String quando = " em " + ultima.inicio().format(DATA) + ".";
        if (!ultima.sucesso()) {
            return new Item("Teste de restauração", Sinal.VERMELHO, "O último teste falhou" + quando, "/backup");
        }
        boolean velho = Duration.between(ultima.inicio(), java.time.LocalDateTime.now()).toDays() > 45;
        return new Item("Teste de restauração", velho ? Sinal.AMARELO : Sinal.VERDE,
                "O último teste passou" + quando, "/backup");
    }

    /** So as ligadas aparecem. A falha gravada e a ultima de cada uma. */
    private List<Item> integracoes() {
        List<Item> itens = new ArrayList<>();
        integracao(itens, "Telegram", "/configuracoes", Integracao.TELEGRAM);
        integracao(itens, "Google Planilhas", "/planilhas", Integracao.PLANILHAS);
        integracao(itens, "Quadro no Notion", "/quadro", Integracao.NOTION);
        integracao(itens, "Aviso de estoque por e-mail", "/configuracoes", Integracao.AVISO_DE_ESTOQUE);
        return itens;
    }

    private void integracao(List<Item> itens, String nome, String caminho, Integracao qual) {
        try {
            repository.ultimaFalha(qual).stream().limit(1).forEach(erro -> itens.add(
                    new Item(nome, erro.isBlank() ? Sinal.VERDE : Sinal.AMARELO,
                            erro.isBlank() ? "Sem falha registrada." : "Última falha: " + erro, caminho)));
        } catch (RuntimeException e) {
            log.warn("Saúde: não li a situação de {}: {}", nome, e.getMessage());
        }
    }

    private static Item servidor() {
        Duration ligado = Duration.ofMillis(ManagementFactory.getRuntimeMXBean().getUptime());
        return new Item("Servidor", Sinal.VERDE, "Ligado há " + (ligado.toDays() > 0 ? ligado.toDays() + " dia(s) e "
                : "") + ligado.toHoursPart() + " h " + ligado.toMinutesPart() + " min.", null);
    }
}
