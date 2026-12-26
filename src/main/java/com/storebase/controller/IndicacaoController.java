package com.storebase.controller;

import com.storebase.model.Indicacao;
import com.storebase.security.Acesso;
import com.storebase.service.IndicacaoService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/indicacoes")
@PreAuthorize(Acesso.INDICACOES)
public class IndicacaoController {

    @Autowired
    private IndicacaoService service;

    public record Nova(int indicadorId, int indicadoId) {
    }

    @GetMapping
    public List<Indicacao> listar() {
        return service.listar();
    }

    @PostMapping
    public ResponseEntity<Indicacao> registrar(@RequestBody Nova nova, Authentication usuario) {
        return ResponseEntity.status(201).body(service.registrar(nova.indicadorId(), nova.indicadoId(),
                Integer.parseInt(usuario.getName())));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> excluir(@PathVariable int id) {
        service.excluir(id);
        return ResponseEntity.noContent().build();
    }
}
