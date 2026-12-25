package com.storebase.api;

import com.storebase.util.Contexto;
import com.storebase.util.TextoUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/** Criar, cancelar e conferir as chaves da API, e o limite de uso de cada uma. */
@Service
public class ChaveApiService {

    private static final String COMECO = "sb_";
    private static final int DIAS_DE_REGISTRO = 90;
    private static final int ACESSOS_NA_TELA = 100;

    @Autowired
    private ChaveApiRepository repository;

    private final SecureRandom aleatorio = new SecureRandom();
    /** Chamadas de cada chave no minuto corrente. Fica na memoria: ao reiniciar, a conta recomeca. */
    private final Map<Integer, Janela> janelas = new ConcurrentHashMap<>();

    private record Janela(long minuto, int chamadas) {
    }

    public ChaveApi.Criada criar(ChaveApi.Nova nova, int autor) {
        String nome = TextoUtil.limitar(nova.nome(), 80);
        if (nome == null) {
            throw new IllegalArgumentException("Dê um nome à chave, como o do programa que vai usar.");
        }
        if (nova.recursos() == null || nova.recursos().isEmpty()) {
            throw new IllegalArgumentException("Escolha o que a chave pode consultar.");
        }
        int limite = nova.limiteMinuto() == null ? 60 : nova.limiteMinuto();
        if (limite < 1 || limite > 600) {
            throw new IllegalArgumentException("O limite vai de 1 a 600 chamadas por minuto.");
        }
        byte[] bytes = new byte[32];
        aleatorio.nextBytes(bytes);
        String chave = COMECO + Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        int id = repository.inserir(nome, Contexto.empresa(), chave.substring(0, 10), resumir(chave),
                nova.recursos(), nova.dadosPessoais(), limite, autor);
        return new ChaveApi.Criada(id, chave);
    }

    public List<ChaveApi> listar() {
        return repository.listar(Contexto.empresa());
    }

    public List<ChaveApi.Acesso> acessos() {
        return repository.acessos(Contexto.empresa(), ACESSOS_NA_TELA);
    }

    public void cancelar(int id, int autor) {
        if (!repository.cancelar(id, Contexto.empresa(), autor)) {
            throw new IllegalArgumentException("Chave não encontrada ou já cancelada.");
        }
    }

    /** A chave em vigor com este texto. */
    Optional<ChaveApi> conferir(String chave) {
        if (chave == null || !chave.startsWith(COMECO) || chave.length() > 100) {
            return Optional.empty();
        }
        return repository.porResumo(resumir(chave));
    }

    /** @return falso quando a chave passou do limite deste minuto */
    boolean dentroDoLimite(ChaveApi chave) {
        long minuto = System.currentTimeMillis() / 60_000;
        Janela janela = janelas.merge(chave.id(), new Janela(minuto, 1), (antes, agora) -> antes.minuto() == minuto
                ? new Janela(minuto, antes.chamadas() + 1) : agora);
        return janela.chamadas() <= chave.limiteMinuto();
    }

    void registrar(ChaveApi chave, String caminho, int status, String origem) {
        repository.registrar(chave.id(), caminho, status, origem);
    }

    @Scheduled(initialDelayString = "PT2M", fixedDelayString = "PT12H")
    public void apagarRegistrosAntigos() {
        try {
            repository.apagarAcessosAntes(LocalDateTime.now().minusDays(DIAS_DE_REGISTRO));
        } catch (RuntimeException e) {
            // Sem banco agora: tenta na proxima vez.
        }
    }

    static String resumir(String chave) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(chave.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
