package com.storebase.service;

import com.storebase.model.Emitente;
import com.storebase.repository.EmitenteRepository;
import com.storebase.util.DocumentoUtil;
import com.storebase.util.MunicipioUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.Locale;
import java.util.Optional;
import java.util.Set;

@Service
public class EmitenteService {

    private static final int TAMANHO_RAZAO_SOCIAL = 150;
    private static final Set<String> REGIMES = Set.of("REGULAR", "SIMPLES");

    @Autowired
    private EmitenteRepository emitenteRepository;

    /** Vazio enquanto a loja nao preencheu a tela de Configuracoes. */
    public Optional<Emitente> buscar() {
        return emitenteRepository.buscar();
    }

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
        if (dados.crt() == null || dados.crt() < 1 || dados.crt() > 4) {
            throw new IllegalArgumentException("Informe o CRT, de 1 a 4.");
        }
        if (dados.regimeIbsCbs() == null || !REGIMES.contains(dados.regimeIbsCbs())) {
            throw new IllegalArgumentException("Informe o regime de IBS e CBS: REGULAR ou SIMPLES.");
        }
        emitenteRepository.salvar(new Emitente(razaoSocial, cnpj, uf, codigoIbge, dados.crt(), dados.regimeIbsCbs()));
    }

    private static String texto(String valor) {
        return valor == null ? "" : valor.trim();
    }
}
