package com.storebase.controller;

import com.storebase.model.Simulador.NovaNovidade;
import com.storebase.model.Simulador.Novidade;
import com.storebase.security.Acesso;
import com.storebase.service.NovidadeFiscalService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/novidades-fiscais")
@PreAuthorize(Acesso.NOVIDADES_FISCAIS)
public class NovidadeFiscalController {

    @Autowired
    private NovidadeFiscalService service;

    @GetMapping
    public List<Novidade> listar() {
        return service.listar();
    }

    @PostMapping
    public ResponseEntity<Integer> anotar(@RequestBody NovaNovidade novidade) {
        return ResponseEntity.status(201).body(service.anotar(novidade));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> excluir(@PathVariable int id) {
        service.excluir(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/agenda")
    @PreAuthorize(Acesso.NOVIDADES_FISCAIS + " and " + Acesso.AGENDA)
    public ResponseEntity<Void> agendar(@PathVariable int id) {
        service.agendar(id);
        return ResponseEntity.noContent().build();
    }
}
