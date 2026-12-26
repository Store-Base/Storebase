package com.storebase.controller;

import com.storebase.model.Retirada;
import com.storebase.security.Acesso;
import com.storebase.service.RetiradaService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/retiradas")
@PreAuthorize(Acesso.RETIRADAS)
public class RetiradaController {

    @Autowired
    private RetiradaService service;

    @GetMapping
    public List<Retirada.Aberta> abertas() {
        return service.abertas();
    }

    @GetMapping("/venda/{vendaId}")
    public Retirada.Situacao situacao(@PathVariable int vendaId) {
        return service.situacao(vendaId);
    }

    @PostMapping("/venda/{vendaId}/marcar")
    public Retirada.Situacao marcar(@PathVariable int vendaId, Authentication usuario) {
        service.marcar(vendaId, Integer.parseInt(usuario.getName()));
        return service.situacao(vendaId);
    }

    @DeleteMapping("/venda/{vendaId}/marcar")
    public Retirada.Situacao desmarcar(@PathVariable int vendaId) {
        service.desmarcar(vendaId);
        return service.situacao(vendaId);
    }

    @PostMapping("/venda/{vendaId}")
    public Retirada.Situacao registrar(@PathVariable int vendaId, @RequestBody Retirada.Pedido pedido,
                                       Authentication usuario) {
        return service.registrar(vendaId, pedido, Integer.parseInt(usuario.getName()));
    }

    @PostMapping("/{id}/estornar")
    public Retirada.Situacao estornar(@PathVariable int id, Authentication usuario) {
        return service.estornar(id, Integer.parseInt(usuario.getName()));
    }
}
