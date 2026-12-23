package com.storebase.controller;

import com.storebase.model.Loja;
import com.storebase.security.Acesso;
import com.storebase.service.LojaService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/lojas")
@PreAuthorize(Acesso.LOJAS)
public class LojaController {

    @Autowired
    private LojaService lojaService;

    public record Dados(String nome, String endereco, Boolean ativa) {
    }

    @GetMapping
    public List<Loja> listar() {
        return lojaService.listar();
    }

    /** As que aparecem na troca de loja e na transferencia. */
    @GetMapping("/ativas")
    @PreAuthorize(Acesso.TODOS)
    public List<Loja> ativas() {
        return lojaService.ativas();
    }

    @PostMapping
    public ResponseEntity<Map<String, Integer>> cadastrar(@RequestBody Dados dados) {
        return ResponseEntity.status(201).body(Map.of("id", lojaService.cadastrar(dados.nome(), dados.endereco())));
    }

    @PutMapping("/{id}")
    public ResponseEntity<Void> atualizar(@PathVariable int id, @RequestBody Dados dados) {
        lojaService.atualizar(id, dados.nome(), dados.endereco(), !Boolean.FALSE.equals(dados.ativa()));
        return ResponseEntity.noContent().build();
    }
}
