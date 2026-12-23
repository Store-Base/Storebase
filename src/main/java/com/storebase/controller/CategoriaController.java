package com.storebase.controller;

import com.storebase.model.Categoria;
import com.storebase.security.Acesso;
import com.storebase.service.CategoriaService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/categorias")
@PreAuthorize(Acesso.CATEGORIAS)
public class CategoriaController {

    @Autowired
    private CategoriaService categoriaService;

    @GetMapping
    @PreAuthorize(Acesso.LER_CATEGORIAS)
    public List<Categoria> listar() {
        return categoriaService.listar();
    }

    @PostMapping
    public ResponseEntity<Void> cadastrar(@RequestBody Categoria categoria) {
        categoriaService.cadastrar(categoria);
        return ResponseEntity.status(201).build();
    }

    @PutMapping("/{id}")
    public ResponseEntity<Void> atualizar(@PathVariable int id, @RequestBody Categoria categoria) {
        categoriaService.atualizar(id, categoria);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> excluir(@PathVariable int id) {
        categoriaService.excluir(id);
        return ResponseEntity.noContent().build();
    }
}
