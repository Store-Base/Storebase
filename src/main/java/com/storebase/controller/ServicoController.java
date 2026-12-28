package com.storebase.controller;

import com.storebase.model.Servico;
import com.storebase.security.Acesso;
import com.storebase.service.ServicoService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/servicos")
@PreAuthorize(Acesso.SERVICOS)
public class ServicoController {

    @Autowired
    private ServicoService servicoService;

    @GetMapping
    @PreAuthorize(Acesso.SERVICOS + " or " + Acesso.ORDENS_SERVICO + " or " + Acesso.RETENCOES
            + " or " + Acesso.AGENDA_TECNICO + " or " + Acesso.COMISSOES)
    public List<Servico> listar() {
        return servicoService.listar();
    }

    @PostMapping
    public ResponseEntity<Map<String, Integer>> criar(@RequestBody Servico servico) {
        return ResponseEntity.status(201).body(Map.of("id", servicoService.criar(servico)));
    }

    @PutMapping("/{id}")
    public ResponseEntity<Void> atualizar(@PathVariable int id, @RequestBody Servico servico) {
        servicoService.atualizar(id, servico);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> excluir(@PathVariable int id) {
        servicoService.excluir(id);
        return ResponseEntity.noContent().build();
    }
}
