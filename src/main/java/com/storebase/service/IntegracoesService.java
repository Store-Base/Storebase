package com.storebase.service;

import com.storebase.model.Integracoes.Chaves;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.repository.IntegracoesRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** O liga e desliga de cada integracao. */
@Service
public class IntegracoesService {

    @Autowired
    private IntegracoesRepository repository;

    @Autowired
    private AuditoriaService auditoria;

    public Chaves chaves() {
        return repository.chaves();
    }

    @Transactional
    public void salvar(Chaves chaves) {
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.CONFIGURACAO_INTEGRACOES, 1);
        repository.salvar(chaves);
        auditoria.registrar(antes);
    }

    public static void exigir(boolean ligada, String nome) {
        if (!ligada) {
            throw new IllegalArgumentException(nome + " está desligado em Configurações, em Integrações.");
        }
    }
}
