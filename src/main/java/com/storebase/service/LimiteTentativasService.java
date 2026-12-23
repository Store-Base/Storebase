package com.storebase.service;

import com.storebase.exception.MuitasTentativasException;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Bloqueia um login depois de cinco senhas erradas seguidas. Vale para logins que
 * nao existem tambem, para o bloqueio nao revelar quais existem. Fica na memoria:
 * reiniciar o servidor zera a contagem.
 */
@Service
public class LimiteTentativasService {

    static final int MAXIMO = 5;
    static final Duration BLOQUEIO = Duration.ofMinutes(5);
    /** Teto de logins guardados, para um ataque com nomes ao acaso nao encher a memoria. */
    private static final int MAXIMO_LOGINS = 10_000;

    private record Tentativas(int quantidade, Instant ultima) {}

    private final Map<String, Tentativas> porLogin = new LinkedHashMap<>() {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Tentativas> maisAntigo) {
            return size() > MAXIMO_LOGINS;
        }
    };

    private final Clock relogio;

    public LimiteTentativasService() {
        this(Clock.systemUTC());
    }

    LimiteTentativasService(Clock relogio) {
        this.relogio = relogio;
    }

    /**
     * Conta a tentativa antes de conferir a senha: contar so depois do erro deixaria
     * passar varias chamadas ao mesmo tempo. Quem acerta chama {@link #limpar}.
     */
    public synchronized void registrar(String login) {
        String chave = chave(login);
        Instant agora = relogio.instant();
        Tentativas atual = porLogin.get(chave);
        if (atual != null && !agora.isBefore(atual.ultima().plus(BLOQUEIO))) {
            atual = null; // o tempo passou: comeca de novo
        }
        if (atual != null && atual.quantidade() >= MAXIMO) {
            throw new MuitasTentativasException(Duration.between(agora, atual.ultima().plus(BLOQUEIO)));
        }
        porLogin.remove(chave); // volta para o fim da fila
        porLogin.put(chave, new Tentativas(atual == null ? 1 : atual.quantidade() + 1, agora));
    }

    public synchronized void limpar(String login) {
        porLogin.remove(chave(login));
    }

    private static String chave(String login) {
        return login.trim().toLowerCase(Locale.ROOT);
    }
}
