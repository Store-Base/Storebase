package com.storebase.service;

import com.storebase.model.Preferencias;
import com.storebase.repository.PreferenciaRepository;
import com.storebase.util.UsuarioAtual;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Optional;

/** As preferencias de quem esta logado. Ninguem le nem grava as de outra pessoa. */
@Service
public class PreferenciaService {

    @Autowired
    private PreferenciaRepository repository;

    @Autowired
    private ObjectMapper objectMapper;

    /** Vazia para quem nunca escolheu: a tela fica como esta neste computador. */
    public Optional<Preferencias> minhas() {
        return repository.daPessoa(UsuarioAtual.id())
                .map(conteudo -> objectMapper.readValue(conteudo, Preferencias.class));
    }

    public Preferencias gravar(Preferencias p) {
        if (p == null) {
            throw new IllegalArgumentException("Informe as preferências.");
        }
        Preferencias conferidas = new Preferencias(umDe(p.tema(), "claro", "escuro", "sistema"),
                Paletas.conferir(p.paleta()), umDe(p.letra(), "normal", "grande", "maior", "enorme"), p.contraste(),
                umDe(p.folga(), "normal", "ampla"), p.semAnimacao(), p.sublinharLinks(), p.calculadora(),
                umDe(p.idioma(), "pt-BR", "en", "es"));
        repository.gravar(UsuarioAtual.id(), objectMapper.writeValueAsString(conferidas));
        return conferidas;
    }

    private static String umDe(String escolha, String... validos) {
        if (escolha == null || !List.of(validos).contains(escolha)) {
            throw new IllegalArgumentException("Preferência inválida.");
        }
        return escolha;
    }
}
