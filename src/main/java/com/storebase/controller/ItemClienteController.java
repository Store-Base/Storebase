package com.storebase.controller;

import com.storebase.model.ItemCliente;
import com.storebase.security.Acesso;
import com.storebase.service.ItemClienteService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
public class ItemClienteController {

    @Autowired
    private ItemClienteService service;

    @GetMapping("/itens-cliente")
    @PreAuthorize(Acesso.USAR_ITENS_CLIENTE)
    public List<ItemCliente> listar(@RequestParam(required = false) Integer clienteId) {
        return service.listar(clienteId);
    }

    @GetMapping("/itens-cliente/{id}")
    @PreAuthorize(Acesso.USAR_ITENS_CLIENTE)
    public ItemCliente.Ficha ficha(@PathVariable int id) {
        return service.ficha(id);
    }

    @PostMapping("/itens-cliente")
    @PreAuthorize(Acesso.USAR_ITENS_CLIENTE)
    public ResponseEntity<Map<String, Integer>> criar(@RequestBody ItemCliente.Entrada item) {
        return ResponseEntity.status(201).body(Map.of("id", service.criar(item)));
    }

    @PutMapping("/itens-cliente/{id}")
    @PreAuthorize(Acesso.USAR_ITENS_CLIENTE)
    public ResponseEntity<Void> atualizar(@PathVariable int id, @RequestBody ItemCliente.Entrada item) {
        service.atualizar(id, item);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/itens-cliente/{id}")
    @PreAuthorize(Acesso.ITENS_CLIENTE)
    public ResponseEntity<Void> excluir(@PathVariable int id) {
        service.excluir(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/itens-cliente/{id}/lembretes")
    @PreAuthorize(Acesso.USAR_ITENS_CLIENTE)
    public ResponseEntity<Void> lembrar(@PathVariable int id, @RequestBody ItemCliente.NovoLembrete lembrete,
                                        Authentication usuario) {
        service.lembrar(id, lembrete, Integer.parseInt(usuario.getName()));
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/itens-cliente/{id}/lembretes/{lembreteId}")
    @PreAuthorize(Acesso.USAR_ITENS_CLIENTE)
    public ResponseEntity<Void> concluir(@PathVariable int id, @PathVariable int lembreteId,
                                         @RequestParam boolean feito, Authentication usuario) {
        service.concluirLembrete(id, lembreteId, feito, Integer.parseInt(usuario.getName()));
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/itens-cliente/{id}/lembretes/{lembreteId}")
    @PreAuthorize(Acesso.USAR_ITENS_CLIENTE)
    public ResponseEntity<Void> removerLembrete(@PathVariable int id, @PathVariable int lembreteId) {
        service.removerLembrete(id, lembreteId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/tipos-item")
    @PreAuthorize(Acesso.USAR_ITENS_CLIENTE)
    public List<ItemCliente.Tipo> tipos() {
        return service.tipos();
    }

    @PostMapping("/tipos-item")
    @PreAuthorize(Acesso.ITENS_CLIENTE)
    public ResponseEntity<Map<String, Integer>> criarTipo(@RequestBody ItemCliente.Tipo tipo) {
        return ResponseEntity.status(201).body(Map.of("id", service.criarTipo(tipo)));
    }

    @PutMapping("/tipos-item/{id}")
    @PreAuthorize(Acesso.ITENS_CLIENTE)
    public ResponseEntity<Void> atualizarTipo(@PathVariable int id, @RequestBody ItemCliente.Tipo tipo) {
        service.atualizarTipo(id, tipo);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/tipos-item/{id}")
    @PreAuthorize(Acesso.ITENS_CLIENTE)
    public ResponseEntity<Void> excluirTipo(@PathVariable int id) {
        service.excluirTipo(id);
        return ResponseEntity.noContent().build();
    }
}
