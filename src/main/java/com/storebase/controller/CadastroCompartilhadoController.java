package com.storebase.controller;

import com.storebase.model.CadastroCompartilhado.Configuracao;
import com.storebase.model.CadastroCompartilhado.Revisao;
import com.storebase.model.CadastroCompartilhado.Tipo;
import com.storebase.model.CadastroCompartilhado.Unificacao;
import com.storebase.security.Acesso;
import com.storebase.service.CadastroCompartilhadoService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

/** Mexe nos cadastros de todas as empresas: so o administrador. */
@RestController
@RequestMapping("/configuracoes/cadastro")
@PreAuthorize(Acesso.ADMINISTRADOR)
public class CadastroCompartilhadoController {

    @Autowired
    private CadastroCompartilhadoService service;

    @GetMapping
    public Configuracao configuracao() {
        return service.configuracao();
    }

    @GetMapping("/{tipo}/conferencia")
    public Revisao revisar(@PathVariable Tipo tipo) {
        return service.revisar(tipo);
    }

    @PostMapping("/{tipo}/unificar")
    public ResponseEntity<Void> unificar(@PathVariable Tipo tipo, @RequestBody(required = false) Unificacao unificacao) {
        service.unificar(tipo, unificacao);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{tipo}/separar")
    public ResponseEntity<Void> separar(@PathVariable Tipo tipo) {
        service.separar(tipo);
        return ResponseEntity.noContent().build();
    }
}
