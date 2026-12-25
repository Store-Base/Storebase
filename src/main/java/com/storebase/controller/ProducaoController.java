package com.storebase.controller;

import com.storebase.model.Producao;
import com.storebase.security.Acesso;
import com.storebase.security.Tela;
import com.storebase.service.ProducaoService;
import com.storebase.util.Permissao;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/producao")
@PreAuthorize(Acesso.PRODUCAO)
public class ProducaoController {

    @Autowired
    private ProducaoService service;

    @GetMapping
    public List<Producao.Feita> historico() {
        return service.historico();
    }

    @PostMapping
    public ResponseEntity<Map<String, Integer>> produzir(@RequestBody Producao.Pedido pedido, Authentication usuario) {
        int id = service.produzir(pedido, Integer.parseInt(usuario.getName()),
                Permissao.temAlguma(Tela.PRODUTOS, Tela.REAJUSTE_PRECOS));
        return ResponseEntity.status(201).body(Map.of("id", id));
    }

    @GetMapping("/receitas")
    public List<Producao.Receita> receitas() {
        return service.listar();
    }

    @PostMapping("/receitas")
    public ResponseEntity<Map<String, Integer>> criar(@RequestBody Producao.ReceitaEntrada receita) {
        return ResponseEntity.status(201).body(Map.of("id", service.salvar(null, receita)));
    }

    @PutMapping("/receitas/{id}")
    public void atualizar(@PathVariable int id, @RequestBody Producao.ReceitaEntrada receita) {
        service.salvar(id, receita);
    }

    @DeleteMapping("/receitas/{id}")
    public void excluir(@PathVariable int id) {
        service.excluir(id);
    }

    @GetMapping("/receitas/{id}/simular")
    public Producao.Simulacao simular(@PathVariable int id, @RequestParam int lotes) {
        return service.simular(id, lotes);
    }
}
