package com.storebase.controller;

import com.storebase.model.Fornecedor;
import com.storebase.security.Acesso;
import com.storebase.service.FornecedorService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/fornecedores")
@PreAuthorize(Acesso.FORNECEDORES)
public class FornecedorController {

    @Autowired
    private FornecedorService fornecedorService;

    @GetMapping
    @PreAuthorize(Acesso.LER_FORNECEDORES)
    public List<Fornecedor> listar() {
        return fornecedorService.listar();
    }

    @PostMapping
    public ResponseEntity<Map<String, Integer>> cadastrar(@RequestBody Fornecedor fornecedor) {
        return ResponseEntity.status(201).body(Map.of("id", fornecedorService.cadastrar(fornecedor)));
    }

    @PutMapping("/{id}")
    public ResponseEntity<Void> atualizar(@PathVariable int id, @RequestBody Fornecedor fornecedor) {
        fornecedorService.atualizar(id, fornecedor);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> excluir(@PathVariable int id) {
        fornecedorService.excluir(id);
        return ResponseEntity.noContent().build();
    }
}
