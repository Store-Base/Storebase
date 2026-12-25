package com.storebase.controller;

import com.storebase.repository.NovidadesRepository;
import com.storebase.security.Acesso;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Ate que versao cada um ja viu o que mudou. O texto das novidades fica nas telas. */
@RestController
@RequestMapping("/novidades")
@PreAuthorize(Acesso.TODOS)
public class NovidadesController {

    public record Visto(String versao) {
    }

    @Autowired
    private NovidadesRepository repository;

    @GetMapping
    public Visto visto(Authentication usuario) {
        return new Visto(repository.versaoVista(Integer.parseInt(usuario.getName())).orElse(null));
    }

    @PutMapping
    public void marcar(@RequestBody Visto visto, Authentication usuario) {
        if (visto.versao() == null || !visto.versao().matches("\\d+(\\.\\d+){1,3}")) {
            throw new IllegalArgumentException("Versão inválida.");
        }
        repository.marcar(Integer.parseInt(usuario.getName()), visto.versao());
    }
}
