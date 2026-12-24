package com.storebase.service;

import com.storebase.model.Atalho;
import com.storebase.repository.AtalhoRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/** Central de atalhos: um conjunto por empresa, igual para todos os computadores. */
@Service
public class AtalhoService {

    /** F5 recarrega a pagina, e F11 e F12 sao do navegador: ficam de fora. */
    private static final Pattern TECLA = Pattern.compile("F([1-46-9]|10)|(Ctrl|Alt)\\+[A-Z0-9]");
    /** Combinacoes que o navegador ou o sistema nao entregam a pagina, ou que fariam falta. */
    private static final Set<String> RESERVADAS = Set.of("Ctrl+A", "Ctrl+C", "Ctrl+F", "Ctrl+L", "Ctrl+N", "Ctrl+P",
            "Ctrl+R", "Ctrl+T", "Ctrl+V", "Ctrl+W", "Ctrl+X", "Ctrl+Y", "Ctrl+Z", "Alt+D", "Alt+E", "Alt+F");

    @Autowired
    private AtalhoRepository atalhoRepository;

    public List<Atalho> listar() {
        Map<String, String> trocadas = atalhoRepository.listar();
        return Arrays.stream(Atalho.Acao.values())
                .map(acao -> new Atalho(acao, trocadas.getOrDefault(acao.name(), acao.padrao()), acao.padrao()))
                .toList();
    }

    /** @param teclas acao e tecla; a acao que nao vier volta ao padrao */
    @Transactional
    public void salvar(Map<String, String> teclas) {
        Map<String, Atalho.Acao> usadas = new HashMap<>();
        Map<String, String> trocadas = new LinkedHashMap<>();
        teclas.keySet().forEach(nome -> {
            if (Arrays.stream(Atalho.Acao.values()).noneMatch(acao -> acao.name().equals(nome))) {
                throw new IllegalArgumentException("Atalho desconhecido: " + nome);
            }
        });
        for (Atalho.Acao acao : Atalho.Acao.values()) {
            String tecla = teclas.getOrDefault(acao.name(), acao.padrao());
            if (tecla == null || !TECLA.matcher(tecla).matches() || RESERVADAS.contains(tecla)) {
                throw new IllegalArgumentException("A tecla " + tecla + " não pode ser usada como atalho.");
            }
            if (usadas.put(tecla, acao) != null) {
                throw new IllegalArgumentException("A tecla " + tecla + " está em dois atalhos.");
            }
            if (!tecla.equals(acao.padrao())) {
                trocadas.put(acao.name(), tecla);
            }
        }
        atalhoRepository.substituir(trocadas);
    }
}
