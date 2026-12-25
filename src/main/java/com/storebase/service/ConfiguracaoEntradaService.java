package com.storebase.service;

import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.repository.ConfiguracaoEntradaRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Service
public class ConfiguracaoEntradaService {

    private static final BigDecimal PADRAO = BigDecimal.valueOf(5);

    @Autowired
    private ConfiguracaoEntradaRepository repository;

    @Autowired
    private AuditoriaService auditoria;

    public BigDecimal alertaDeCusto() {
        return repository.alertaDeCusto().orElse(PADRAO);
    }

    @Transactional
    public void salvar(BigDecimal percentual) {
        if (percentual == null || percentual.signum() < 0 || percentual.compareTo(BigDecimal.valueOf(999)) > 0) {
            throw new IllegalArgumentException("Informe de 0 a 999%.");
        }
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.CONFIGURACAO_ENTRADA, 1);
        repository.salvar(percentual);
        auditoria.registrar(antes);
    }
}
