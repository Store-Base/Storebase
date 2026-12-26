package com.storebase.controller;

import com.storebase.model.LeveJunto;
import com.storebase.security.Acesso;
import com.storebase.service.LeveJuntoService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/leve-junto")
@PreAuthorize(Acesso.LEVE_JUNTO)
public class LeveJuntoController {

    @Autowired
    private LeveJuntoService service;

    public record Par(int produtoId, int sugeridoId) {
    }

    @GetMapping
    public List<LeveJunto.Par> listar() {
        return service.listar();
    }

    @PostMapping
    public ResponseEntity<Void> adicionar(@RequestBody Par par) {
        service.adicionar(par.produtoId(), par.sugeridoId());
        return ResponseEntity.status(201).build();
    }

    @DeleteMapping("/{produtoId}/{sugeridoId}")
    public ResponseEntity<Void> excluir(@PathVariable int produtoId, @PathVariable int sugeridoId) {
        service.excluir(produtoId, sugeridoId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/sugestoes")
    @PreAuthorize(Acesso.VENDER)
    public List<LeveJunto.Sugestao> sugerir(@RequestParam List<Integer> produtos) {
        return service.sugerir(produtos);
    }
}
