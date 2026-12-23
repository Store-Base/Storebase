package com.storebase.controller;

import com.storebase.model.PedidoCompra;
import com.storebase.security.Acesso;
import com.storebase.service.PedidoCompraService;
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
@RequestMapping("/pedidos-compra")
@PreAuthorize(Acesso.PEDIDOS_COMPRA)
public class PedidoCompraController {

    @Autowired
    private PedidoCompraService pedidoService;

    @GetMapping
    @PreAuthorize(Acesso.LER_PEDIDOS_COMPRA)
    public List<PedidoCompra> listar() {
        return pedidoService.listar();
    }

    @GetMapping("/sugestoes")
    public List<PedidoCompra.Sugestao> sugestoes() {
        return pedidoService.sugestoes();
    }

    @PostMapping
    public ResponseEntity<Map<String, Integer>> registrar(@RequestBody PedidoCompra.Entrada pedido,
                                                          Authentication usuario) {
        int id = pedidoService.registrar(pedido, Integer.parseInt(usuario.getName()));
        return ResponseEntity.status(201).body(Map.of("id", id));
    }

    @PostMapping("/{id}/cancelar")
    public ResponseEntity<Void> cancelar(@PathVariable int id) {
        pedidoService.cancelar(id);
        return ResponseEntity.noContent().build();
    }
}
