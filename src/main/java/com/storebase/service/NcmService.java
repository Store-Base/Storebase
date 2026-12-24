package com.storebase.service;

import com.storebase.integracao.ClienteHttp;
import com.storebase.model.Ncm;
import com.storebase.repository.NcmRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** A tabela NCM, baixada da BrasilAPI e guardada para funcionar sem internet. */
@Service
public class NcmService {

    /** Abaixo disso a resposta veio pela metade: a tabela tem mais de dez mil codigos de oito digitos. */
    private final int minimo;
    private final String endereco;

    @Autowired
    private NcmRepository repository;
    @Autowired
    private ClienteHttp http;

    public NcmService(@Value("${storebase.brasilapi.url:https://brasilapi.com.br}") String endereco,
                      @Value("${storebase.brasilapi.ncm-minimo:1000}") int minimo) {
        this.endereco = endereco;
        this.minimo = minimo;
    }

    public Ncm.Situacao situacao() {
        return repository.situacao();
    }

    public List<Ncm> buscar(String termo) {
        return termo == null || termo.trim().length() < 2 ? List.of() : repository.buscar(termo.trim());
    }

    public List<Ncm.Problema> problemas() {
        return repository.problemas();
    }

    /** Fora de transacao: a conexao com o banco nao fica presa esperando a internet. */
    public Ncm.Situacao atualizar() {
        JsonNode resposta;
        try {
            resposta = http.enviar("BrasilAPI", "GET", endereco + "/api/ncm/v1",
                    Map.of("Accept", "application/json"), null);
        } catch (ClienteHttp.Falha e) {
            throw new IllegalArgumentException(e.getMessage());
        }
        List<Ncm> lista = new ArrayList<>();
        for (JsonNode item : resposta) {
            String codigo = item.path("codigo").asString("").replace(".", "");
            String descricao = item.path("descricao").asString("").replaceAll("<[^>]*>", "").trim();
            if (codigo.matches("\\d{8}") && !descricao.isEmpty()) {
                lista.add(new Ncm(codigo, descricao.length() > 1000 ? descricao.substring(0, 1000) : descricao));
            }
        }
        if (lista.size() < minimo) {
            throw new IllegalArgumentException("A BrasilAPI não devolveu a tabela completa. A cópia anterior "
                    + "continua valendo; tente de novo mais tarde.");
        }
        repository.substituir(lista);
        return repository.situacao();
    }
}
