package com.storebase.controller;

import com.storebase.model.AnaliseClientes;
import com.storebase.security.Acesso;
import com.storebase.service.AnaliseClienteService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/analise-clientes")
@PreAuthorize(Acesso.ANALISE_CLIENTES)
public class AnaliseClienteController {

    @Autowired
    private AnaliseClienteService service;

    public record Dupla(int um, int outro) {
    }

    @GetMapping
    public AnaliseClientes analisar() {
        return service.analisar();
    }

    @PostMapping("/juntar")
    public ResponseEntity<Void> juntar(@RequestBody AnaliseClientes.Juncao juncao) {
        service.juntar(juncao);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/diferentes")
    public ResponseEntity<Void> marcarDiferentes(@RequestBody Dupla dupla, Authentication usuario) {
        service.marcarDiferentes(dupla.um(), dupla.outro(), Integer.parseInt(usuario.getName()));
        return ResponseEntity.noContent().build();
    }
}
