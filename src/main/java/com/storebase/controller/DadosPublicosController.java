package com.storebase.controller;

import com.storebase.model.DadosPublicos.Ddd;
import com.storebase.model.DadosPublicos.Expectativas;
import com.storebase.model.DadosPublicos.Indice;
import com.storebase.model.DadosPublicos.Livro;
import com.storebase.model.DadosPublicos.Malha;
import com.storebase.security.Acesso;
import com.storebase.service.DadosPublicosService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class DadosPublicosController {

    @Autowired
    private DadosPublicosService service;

    @GetMapping("/consultas/isbn/{isbn}")
    @PreAuthorize(Acesso.CONSULTAR_ISBN)
    public Livro livro(@PathVariable String isbn) {
        return service.livro(isbn);
    }

    @GetMapping("/consultas/ddd/{ddd}")
    @PreAuthorize(Acesso.CONSULTAR_DDD)
    public Ddd ddd(@PathVariable String ddd) {
        return service.ddd(ddd);
    }

    @GetMapping("/mapa-clientes/malha")
    @PreAuthorize(Acesso.MAPA_CLIENTES)
    public Malha malha() {
        return service.malha();
    }

    @GetMapping("/expectativas")
    @PreAuthorize(Acesso.EXPECTATIVAS)
    public Expectativas expectativas(@RequestParam(defaultValue = "false") boolean agora) {
        return service.expectativas(agora);
    }

    @GetMapping("/indices/{nome}")
    @PreAuthorize(Acesso.LER_INDICES)
    public Indice indice(@PathVariable String nome) {
        return service.indice(nome);
    }
}
