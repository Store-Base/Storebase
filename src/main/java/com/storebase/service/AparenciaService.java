package com.storebase.service;

import com.storebase.model.Aparencia;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.repository.AparenciaRepository;
import com.storebase.util.ImagemUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.regex.Pattern;

/** Cor e logo do sistema em cada empresa. */
@Service
public class AparenciaService {

    private static final Pattern COR = Pattern.compile("#[0-9a-fA-F]{6}");
    /** O menu e os botoes tem letra branca: e o minimo de contraste para texto pequeno nas regras de acessibilidade. */
    private static final double CONTRASTE_MINIMO = 4.5;

    @Autowired
    private AparenciaRepository repository;

    @Autowired
    private AuditoriaService auditoria;

    public Aparencia buscar() {
        return repository.buscar().orElse(Aparencia.PADRAO);
    }

    @Transactional
    public void salvar(Aparencia aparencia) {
        if (aparencia == null) {
            throw new IllegalArgumentException("Informe a cor ou o logo.");
        }
        Aparencia nova = new Aparencia(conferirCor(aparencia.cor()), ImagemUtil.conferirLogo(aparencia.logo()),
                Paletas.conferir(aparencia.tema()));
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.CONFIGURACAO_APARENCIA, 1);
        repository.salvar(nova);
        auditoria.registrar(antes);
    }

    private static String conferirCor(String cor) {
        if (cor == null || cor.isBlank()) {
            return null;
        }
        if (!COR.matcher(cor).matches()) {
            throw new IllegalArgumentException("Cor inválida.");
        }
        if (1.05 / (luminancia(cor) + 0.05) < CONTRASTE_MINIMO) {
            throw new IllegalArgumentException("Essa cor é clara demais: a letra branca do menu não se lê sobre ela.");
        }
        return cor.toLowerCase();
    }

    /** Luminancia relativa, como definida pela WCAG. */
    private static double luminancia(String cor) {
        double[] pesos = {0.2126, 0.7152, 0.0722};
        double soma = 0;
        for (int i = 0; i < 3; i++) {
            double canal = Integer.parseInt(cor.substring(1 + i * 2, 3 + i * 2), 16) / 255.0;
            soma += pesos[i] * (canal <= 0.04045 ? canal / 12.92 : Math.pow((canal + 0.055) / 1.055, 2.4));
        }
        return soma;
    }
}
