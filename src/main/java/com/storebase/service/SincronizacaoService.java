package com.storebase.service;

import com.storebase.util.Contexto;
import com.storebase.util.UsuarioAtual;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.concurrent.locks.ReentrantLock;

/**
 * De tempos em tempos, com o servidor ligado, consulta o Notion e o Google. O computador da loja nao e publico, entao
 * eles nao tem como avisar: e o sistema que pergunta. Uma sincronizacao por vez.
 */
@Service
public class SincronizacaoService {

    private static final Logger log = LoggerFactory.getLogger(SincronizacaoService.class);

    @Autowired
    private NotionService notion;
    @Autowired
    private GoogleService google;
    @Autowired
    private EmpresaService empresas;

    private final ReentrantLock vez = new ReentrantLock();

    @Scheduled(initialDelayString = "PT1M", fixedDelayString = "PT1M")
    public void verificar() {
        if (!vez.tryLock()) {
            return;
        }
        try {
            for (Contexto.Local local : empresas.locaisAtivos()) {
                Contexto.usar(local);
                try {
                    notion.sincronizar(true);
                } catch (RuntimeException e) {
                    log.warn("Falha no Notion da empresa {}: {}", local.empresaId(), e.getMessage());
                } finally {
                    Contexto.limpar();
                }
            }
            google.sincronizarTodas(true);
        } catch (RuntimeException e) {
            log.warn("Falha na sincronização do quadro: {}", e.getMessage());
        } finally {
            Contexto.limpar();
            vez.unlock();
        }
    }

    /** O botao "Sincronizar agora": o Notion da empresa atual e a conta Google de quem clicou. */
    public void agora() {
        if (!vez.tryLock()) {
            throw new IllegalArgumentException("Já há uma sincronização em andamento. Tente em instantes.");
        }
        try {
            notion.sincronizar(false);
            google.sincronizar(UsuarioAtual.id());
        } finally {
            vez.unlock();
        }
    }
}
