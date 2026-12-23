package com.storebase.controller;

import com.storebase.security.Acesso;
import com.storebase.service.KitService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/kits")
@PreAuthorize(Acesso.KITS)
public class KitController {

    @Autowired
    private KitService kitService;

    @GetMapping
    public List<KitService.Kit> listar() {
        return kitService.listar();
    }

    @PostMapping
    public ResponseEntity<Map<String, Integer>> cadastrar(@RequestBody KitService.Pedido pedido) {
        return ResponseEntity.status(201).body(Map.of("id", kitService.cadastrar(pedido)));
    }

    @PutMapping("/{id}")
    public ResponseEntity<Void> atualizar(@PathVariable int id, @RequestBody KitService.Pedido pedido) {
        kitService.atualizar(id, pedido);
        return ResponseEntity.noContent().build();
    }
}
