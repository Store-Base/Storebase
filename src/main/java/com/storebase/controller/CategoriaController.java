package com.storebase.controller;

import com.storebase.model.Categoria;
import com.storebase.service.CategoriaService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/categorias")
@PreAuthorize("hasAnyRole('ADMINISTRADOR','GERENTE_ESTOQUE')")
public class CategoriaController {

    @Autowired
    private CategoriaService categoriaService;

    /** O vendedor tambem le: a tela de venda usa o limite de desconto. */
    @GetMapping
    @PreAuthorize("hasAnyRole('ADMINISTRADOR','VENDEDOR','GERENTE_ESTOQUE')")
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
