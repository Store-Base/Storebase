package com.storebase.controller;

import com.storebase.model.Retencao;
import com.storebase.security.Acesso;
import com.storebase.service.RetencaoService;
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

@RestController
@RequestMapping("/retencoes")
@PreAuthorize(Acesso.RETENCOES)
public class RetencaoController {

    @Autowired
    private RetencaoService retencaoService;

    @GetMapping
    public List<Retencao.Regra> listar() {
        return retencaoService.listar();
    }

    @PostMapping
    public ResponseEntity<Void> incluir(@RequestBody Retencao.Regra regra) {
        retencaoService.incluir(regra);
        return ResponseEntity.status(201).build();
    }

    @PutMapping("/{id}")
    public ResponseEntity<Void> atualizar(@PathVariable int id, @RequestBody Retencao.Regra regra) {
        retencaoService.atualizar(id, regra);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> excluir(@PathVariable int id) {
        retencaoService.excluir(id);
        return ResponseEntity.noContent().build();
    }
}
