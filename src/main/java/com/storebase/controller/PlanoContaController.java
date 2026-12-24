package com.storebase.controller;

import com.storebase.model.PlanoContas.Configuracao;
import com.storebase.model.PlanoContas.Conta;
import com.storebase.model.PlanoContas.Linha;
import com.storebase.model.PlanoContas.TipoDaForma;
import com.storebase.security.Acesso;
import com.storebase.service.PlanoContaService;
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
@RequestMapping("/plano-contas")
public class PlanoContaController {

    @Autowired
    private PlanoContaService service;

    public record Automaticos(Configuracao tipos, List<TipoDaForma> formas) {
    }

    @GetMapping
    @PreAuthorize(Acesso.LER_PLANO)
    public List<Conta> listar() {
        return service.listar();
    }

    @PostMapping
    @PreAuthorize(Acesso.PLANO_CONTAS)
    public ResponseEntity<Conta> cadastrar(@RequestBody Conta conta) {
        return ResponseEntity.status(201).body(service.cadastrar(conta));
    }

    @PutMapping("/{id}")
    @PreAuthorize(Acesso.PLANO_CONTAS)
    public ResponseEntity<Void> atualizar(@PathVariable int id, @RequestBody Conta conta) {
        service.atualizar(id, conta);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{id}")
    @PreAuthorize(Acesso.PLANO_CONTAS)
    public ResponseEntity<Void> excluir(@PathVariable int id) {
        service.excluir(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/automaticos")
    @PreAuthorize(Acesso.LER_PLANO)
    public Automaticos automaticos() {
        return new Automaticos(service.buscarConfiguracao(), service.listarTiposDasFormas());
    }

    @PutMapping("/automaticos")
    @PreAuthorize(Acesso.CONFIGURACOES)
    public ResponseEntity<Void> salvarAutomaticos(@RequestBody Automaticos automaticos) {
        service.salvarConfiguracao(automaticos.tipos(), automaticos.formas());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/linhas")
    @PreAuthorize(Acesso.PLANO_CONTAS)
    public List<Linha> linhas() {
        return service.listarLinhas();
    }

    @PutMapping("/linhas")
    @PreAuthorize(Acesso.PLANO_CONTAS)
    public ResponseEntity<Void> salvarLinhas(@RequestBody List<Linha> linhas) {
        service.salvarLinhas(linhas);
        return ResponseEntity.noContent().build();
    }
}
