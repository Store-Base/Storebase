package com.storebase.controller;

import com.storebase.model.Transferencia;
import com.storebase.security.Acesso;
import com.storebase.service.TransferenciaService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/transferencias")
@PreAuthorize(Acesso.TRANSFERENCIAS)
public class TransferenciaController {

    @Autowired
    private TransferenciaService transferenciaService;

    @GetMapping
    public List<Transferencia> listar() {
        return transferenciaService.listar();
    }

    @GetMapping("/estoque")
    public List<Transferencia.NaLoja> estoquePorLoja(@RequestParam int produtoId) {
        return transferenciaService.estoquePorLoja(produtoId);
    }

    @PostMapping
    public ResponseEntity<Map<String, Integer>> transferir(@RequestBody Transferencia.Pedido pedido,
                                                           Authentication usuario) {
        int id = transferenciaService.transferir(pedido, Integer.parseInt(usuario.getName()));
        return ResponseEntity.status(201).body(Map.of("id", id));
    }
}
