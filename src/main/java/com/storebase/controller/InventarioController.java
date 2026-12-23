package com.storebase.controller;

import com.storebase.repository.InventarioRepository;
import com.storebase.security.Acesso;
import com.storebase.service.InventarioService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/inventarios")
@PreAuthorize(Acesso.INVENTARIO)
public class InventarioController {

    @Autowired
    private InventarioService inventarioService;

    @GetMapping
    public List<InventarioRepository.Inventario> listar() {
        return inventarioService.listar();
    }

    @GetMapping("/{id}")
    public InventarioService.Detalhe detalhar(@PathVariable int id) {
        return inventarioService.detalhar(id);
    }

    @PostMapping
    public ResponseEntity<Map<String, Integer>> abrir(@RequestBody InventarioService.Abertura abertura,
                                                      Authentication usuario) {
        int id = inventarioService.abrir(abertura, Integer.parseInt(usuario.getName()));
        return ResponseEntity.status(201).body(Map.of("id", id));
    }

    @PostMapping("/{id}/contagens")
    public ResponseEntity<Void> contar(@PathVariable int id, @RequestBody InventarioService.Contagem contagem) {
        inventarioService.contar(id, contagem);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{id}/itens/{produtoId}")
    public ResponseEntity<Void> remover(@PathVariable int id, @PathVariable int produtoId) {
        inventarioService.remover(id, produtoId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/aplicar")
    public Map<String, Integer> aplicar(@PathVariable int id, Authentication usuario) {
        return Map.of("ajustados", inventarioService.aplicar(id, Integer.parseInt(usuario.getName())));
    }

    @PostMapping("/{id}/cancelar")
    public ResponseEntity<Void> cancelar(@PathVariable int id, Authentication usuario) {
        inventarioService.cancelar(id, Integer.parseInt(usuario.getName()));
        return ResponseEntity.noContent().build();
    }
}
