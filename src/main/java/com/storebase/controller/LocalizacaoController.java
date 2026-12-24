package com.storebase.controller;

import com.storebase.model.Localizacao;
import com.storebase.security.Acesso;
import com.storebase.service.LocalizacaoService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
public class LocalizacaoController {

    @Autowired
    private LocalizacaoService service;

    /** Os nomes aparecem onde a localizacao aparece. */
    @GetMapping("/localizacao/nomes")
    @PreAuthorize(Acesso.TODOS)
    public Localizacao.Nomes nomes() {
        return service.nomes();
    }

    @PutMapping("/localizacao/nomes")
    @PreAuthorize(Acesso.CONFIGURACOES)
    public Localizacao.Nomes salvarNomes(@RequestBody Localizacao.Nomes nomes) {
        service.salvarNomes(nomes);
        return service.nomes();
    }

    @PutMapping("/estoque/{produtoId}/localizacao")
    @PreAuthorize(Acesso.ESTOQUE)
    public ResponseEntity<Void> mudar(@PathVariable int produtoId, @RequestBody Localizacao local) {
        service.mudar(produtoId, local);
        return ResponseEntity.noContent().build();
    }
}
