package com.storebase.controller;

import com.storebase.model.Produto;
import com.storebase.security.Acesso;
import com.storebase.service.VariacaoService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/produtos/{id}/variacoes")
@PreAuthorize(Acesso.PRODUTOS)
public class VariacaoController {

    @Autowired
    private VariacaoService variacaoService;

    @GetMapping
    public List<Produto> listar(@PathVariable int id) {
        return variacaoService.listar(id);
    }

    @PostMapping
    public ResponseEntity<Map<String, Integer>> gerar(@PathVariable int id, @RequestBody VariacaoService.Grade grade) {
        return ResponseEntity.status(201).body(Map.of("criadas", variacaoService.gerar(id, grade)));
    }
}
