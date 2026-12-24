package com.storebase.controller;

import com.storebase.model.Empresa;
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

    @GetMapping("/destinos")
    public List<Empresa> destinos(Authentication usuario) {
        return transferenciaService.destinos(id(usuario));
    }

    @GetMapping("/correspondente")
    public Transferencia.Correspondencia corresponder(@RequestParam int destinoId, @RequestParam int produtoId,
                                                      Authentication usuario) {
        return transferenciaService.corresponder(destinoId, produtoId, id(usuario));
    }

    @GetMapping("/produtos")
    public List<Transferencia.Produto> produtosDoDestino(@RequestParam int destinoId, @RequestParam String busca,
                                                         Authentication usuario) {
        return transferenciaService.produtosDoDestino(destinoId, busca, id(usuario));
    }

    @PostMapping
    public ResponseEntity<Map<String, Integer>> transferir(@RequestBody Transferencia.Pedido pedido,
                                                           Authentication usuario) {
        int id = transferenciaService.transferir(pedido, id(usuario));
        return ResponseEntity.status(201).body(Map.of("id", id));
    }

    private static int id(Authentication usuario) {
        return Integer.parseInt(usuario.getName());
    }
}
