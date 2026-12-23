package com.storebase.service;

import com.storebase.model.Emitente;
import com.storebase.model.RegimeTributario;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.repository.EmitenteRepository;
import com.storebase.util.DocumentoUtil;
import com.storebase.util.MunicipioUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

@Service
public class EmitenteService {

    private static final int TAMANHO_RAZAO_SOCIAL = 150;

    @Autowired
    private AuditoriaService auditoria;

    @Autowired
    private EmitenteRepository emitenteRepository;

    /** Vazio enquanto a loja nao preencheu a tela de Configuracoes. */
    public Optional<Emitente> buscar() {
        return emitenteRepository.buscar();
    }

    @Transactional
    public void salvar(Emitente dados) {
        String razaoSocial = texto(dados.razaoSocial());
        if (razaoSocial.isEmpty()) {
            throw new IllegalArgumentException("Informe a razão social.");
        }
        if (razaoSocial.length() > TAMANHO_RAZAO_SOCIAL) {
            throw new IllegalArgumentException("A razão social deve ter até " + TAMANHO_RAZAO_SOCIAL + " caracteres.");
        }
        String cnpj = DocumentoUtil.limpar(dados.cnpj());
        if (DocumentoUtil.tipo(cnpj) != DocumentoUtil.Tipo.CNPJ || !DocumentoUtil.valido(cnpj)) {
            throw new IllegalArgumentException("CNPJ inválido. Confira os caracteres digitados.");
        }
        String uf = texto(dados.uf()).toUpperCase(Locale.ROOT);
        MunicipioUtil.validarUf(uf);
        String codigoIbge = texto(dados.codigoIbge());
        MunicipioUtil.validarCodigoIbge(codigoIbge, uf);
        RegimeTributario regime = dados.regimeTributario() != null
                ? dados.regimeTributario() : RegimeTributario.doCrt(dados.crt()).orElse(null);
        Integer crt = regime != null ? Integer.valueOf(regime.crt()) : dados.crt();
        if (crt == null || crt < 1 || crt > 4) {
            throw new IllegalArgumentException("Informe o regime tributário ou o CRT, de 1 a 4.");
        }
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.LOJA, 1);
        emitenteRepository.salvar(new Emitente(razaoSocial, cnpj, uf, codigoIbge, crt,
                definirIbsCbs(regime, dados.regimeIbsCbs()), regime));
        auditoria.registrar(antes);
    }

    /** So o Simples escolhe. Nos outros regimes, vale a unica opcao que a lei da, sem precisar informar. */
    private static String definirIbsCbs(RegimeTributario regime, String informado) {
        List<String> opcoes = regime != null ? regime.regimesIbsCbs() : List.of(RegimeTributario.REGULAR);
        if (opcoes.size() == 1) {
            return opcoes.get(0);
        }
        if (informado == null || !opcoes.contains(informado)) {
            throw new IllegalArgumentException("Informe o regime de IBS e CBS: REGULAR ou SIMPLES.");
        }
        return informado;
    }

    private static String texto(String valor) {
        return valor == null ? "" : valor.trim();
    }
}
