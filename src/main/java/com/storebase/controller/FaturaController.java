package com.storebase.controller;

import com.storebase.model.Fatura;
import com.storebase.security.Acesso;
import com.storebase.service.FaturaService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/faturas")
@PreAuthorize(Acesso.FATURAS)
public class FaturaController {

    @Autowired
    private FaturaService faturaService;

    @GetMapping
    @PreAuthorize(Acesso.FATURAS + " or " + Acesso.CONTAS_RECEBER)
    public List<Fatura> listar() {
        return faturaService.listar();
    }

    @PostMapping
    public ResponseEntity<Map<String, Integer>> gerar(@RequestBody Fatura.Pedido pedido, Authentication usuario) {
        int id = faturaService.gerar(pedido, Integer.parseInt(usuario.getName()));
        return ResponseEntity.status(201).body(Map.of("id", id));
    }

    @PostMapping("/lote")
    public ResponseEntity<Map<String, Integer>> gerarEmLote(@RequestBody Fatura.Lote lote, Authentication usuario) {
        int quantas = faturaService.gerarEmLote(lote, Integer.parseInt(usuario.getName()));
        return ResponseEntity.status(201).body(Map.of("faturas", quantas));
    }

    @PostMapping("/{id}/cancelar")
    public ResponseEntity<Void> cancelar(@PathVariable int id) {
        faturaService.cancelar(id);
        return ResponseEntity.noContent().build();
    }
}
