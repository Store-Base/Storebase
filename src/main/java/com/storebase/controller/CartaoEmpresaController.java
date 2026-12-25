package com.storebase.controller;

import com.storebase.model.Cartao;
import com.storebase.security.Acesso;
import com.storebase.service.CartaoEmpresaService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/cartoes-empresa")
@PreAuthorize(Acesso.CARTAO_EMPRESA)
public class CartaoEmpresaController {

    @Autowired
    private CartaoEmpresaService service;

    @GetMapping
    public List<Cartao.DaEmpresa> listar() {
        return service.listar();
    }

    @PostMapping
    public ResponseEntity<Map<String, Integer>> cadastrar(@RequestBody Cartao.DaEmpresa cartao) {
        return ResponseEntity.status(201).body(Map.of("id", service.cadastrar(cartao)));
    }

    @PutMapping("/{id}")
    public ResponseEntity<Void> atualizar(@PathVariable int id, @RequestBody Cartao.DaEmpresa cartao) {
        service.atualizar(id, cartao);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/compras")
    public ResponseEntity<Void> comprar(@RequestBody Cartao.Compra compra, Authentication auth) {
        service.comprar(compra, Integer.parseInt(auth.getName()));
        return ResponseEntity.status(201).build();
    }

    @PostMapping("/compras/{id}/cancelar")
    public ResponseEntity<Void> cancelar(@PathVariable int id) {
        service.cancelarCompra(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}/faturas")
    public List<Cartao.Fatura> faturas(@PathVariable int id) {
        return service.faturas(id);
    }

    @PostMapping("/{id}/faturas/{mes}/fechar")
    public ResponseEntity<Void> fechar(@PathVariable int id, @PathVariable String mes, Authentication auth) {
        service.fechar(id, mes, Integer.parseInt(auth.getName()));
        return ResponseEntity.status(201).build();
    }

    @PostMapping("/{id}/faturas/{contaId}/reabrir")
    public ResponseEntity<Void> reabrir(@PathVariable int id, @PathVariable int contaId) {
        service.reabrir(id, contaId);
        return ResponseEntity.noContent().build();
    }
}
