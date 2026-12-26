package com.storebase.controller;

import com.storebase.model.ModeloOrdem;
import com.storebase.security.Acesso;
import com.storebase.service.ModeloOrdemService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
public class ModeloOrdemController {

    @Autowired
    private ModeloOrdemService service;

    @GetMapping("/modelos-ordem")
    @PreAuthorize(Acesso.LER_MODELOS_ORDEM)
    public List<ModeloOrdem> listar() {
        return service.listar();
    }

    @PostMapping("/modelos-ordem")
    @PreAuthorize(Acesso.MODELOS_ORDEM)
    public ResponseEntity<Map<String, Integer>> criar(@RequestBody ModeloOrdem modelo) {
        return ResponseEntity.status(201).body(Map.of("id", service.criar(modelo)));
    }

    @PutMapping("/modelos-ordem/{id}")
    @PreAuthorize(Acesso.MODELOS_ORDEM)
    public ResponseEntity<Void> atualizar(@PathVariable int id, @RequestBody ModeloOrdem modelo) {
        service.atualizar(id, modelo);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/modelos-ordem/{id}")
    @PreAuthorize(Acesso.MODELOS_ORDEM)
    public ResponseEntity<Void> excluir(@PathVariable int id) {
        service.excluir(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/ordens-servico/{ordemId}/conferencia")
    @PreAuthorize(Acesso.ORDENS_SERVICO)
    public List<ModeloOrdem.Conferencia> conferencia(@PathVariable int ordemId) {
        return service.conferencia(ordemId);
    }

    @PostMapping("/ordens-servico/{ordemId}/conferencia")
    @PreAuthorize(Acesso.ORDENS_SERVICO)
    public ResponseEntity<Void> incluir(@PathVariable int ordemId, @RequestBody ModeloOrdem.NovaConferencia item) {
        service.incluir(ordemId, item);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/ordens-servico/{ordemId}/conferencia/{id}")
    @PreAuthorize(Acesso.ORDENS_SERVICO)
    public ResponseEntity<Void> marcar(@PathVariable int ordemId, @PathVariable int id, @RequestParam boolean feito,
                                       Authentication usuario) {
        service.marcar(ordemId, id, feito, Integer.parseInt(usuario.getName()));
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/ordens-servico/{ordemId}/conferencia/{id}")
    @PreAuthorize(Acesso.ORDENS_SERVICO)
    public ResponseEntity<Void> remover(@PathVariable int ordemId, @PathVariable int id) {
        service.remover(ordemId, id);
        return ResponseEntity.noContent().build();
    }
}
