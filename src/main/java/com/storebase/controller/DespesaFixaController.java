package com.storebase.controller;

import com.storebase.model.DespesaFixa;
import com.storebase.security.Acesso;
import com.storebase.service.DespesaFixaService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/despesas-fixas")
@PreAuthorize(Acesso.DESPESAS_FIXAS)
public class DespesaFixaController {

    @Autowired
    private DespesaFixaService service;

    @GetMapping
    public List<DespesaFixa> listar() {
        return service.listar();
    }

    @PostMapping
    public ResponseEntity<Void> cadastrar(@RequestBody DespesaFixa despesa, Authentication usuario) {
        service.cadastrar(despesa, Integer.parseInt(usuario.getName()));
        return ResponseEntity.status(201).build();
    }

    @PutMapping("/{id}")
    public ResponseEntity<Void> atualizar(@PathVariable int id, @RequestBody DespesaFixa despesa) {
        service.atualizar(id, despesa);
        return ResponseEntity.noContent().build();
    }
}
