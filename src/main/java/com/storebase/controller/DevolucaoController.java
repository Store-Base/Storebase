package com.storebase.controller;

import com.storebase.model.Devolucao;
import com.storebase.security.Acesso;
import com.storebase.service.DevolucaoService;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/devolucoes")
@PreAuthorize(Acesso.DEVOLUCOES)
public class DevolucaoController {

    @Autowired
    private DevolucaoService devolucaoService;

    @GetMapping
    public List<Devolucao> listar() {
        return devolucaoService.listar();
    }

    @GetMapping("/{id}")
    public Devolucao buscarPorId(@PathVariable int id) {
        return devolucaoService.buscarPorId(id);
    }

    @Operation(summary = "Itens da venda que ainda podem ser devolvidos, com o valor pago em cada um")
    @GetMapping("/venda/{vendaId}")
    public Devolucao.Disponivel buscarDisponivel(@PathVariable int vendaId) {
        return devolucaoService.buscarDisponivel(vendaId);
    }

    @PostMapping
    public ResponseEntity<Devolucao> registrar(@RequestBody Devolucao.Pedido pedido, Authentication usuario) {
        return ResponseEntity.status(201)
                .body(devolucaoService.registrar(pedido, Integer.parseInt(usuario.getName())));
    }
}
