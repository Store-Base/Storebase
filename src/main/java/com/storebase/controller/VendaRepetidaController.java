package com.storebase.controller;

import com.storebase.model.VendaRepetida;
import com.storebase.security.Acesso;
import com.storebase.service.VendaRepetidaService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/vendas-repetidas")
@PreAuthorize(Acesso.VENDAS_REPETIDAS)
public class VendaRepetidaController {

    @Autowired
    private VendaRepetidaService service;

    @GetMapping
    public List<VendaRepetida> listar() {
        return service.listar();
    }

    /** A tela de venda precisa ler a repeticao para preencher o pedido. */
    @GetMapping("/{id}")
    public VendaRepetida buscar(@PathVariable int id) {
        return service.buscar(id);
    }

    @PostMapping
    public ResponseEntity<VendaRepetida> criar(@RequestBody VendaRepetida dados, Authentication usuario) {
        return ResponseEntity.status(201).body(service.criar(dados, Integer.parseInt(usuario.getName())));
    }

    @PutMapping("/{id}")
    public VendaRepetida atualizar(@PathVariable int id, @RequestBody VendaRepetida dados) {
        return service.atualizar(id, dados);
    }

    @PostMapping("/{id}/pular")
    public VendaRepetida pular(@PathVariable int id) {
        return service.pular(id);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> excluir(@PathVariable int id) {
        service.excluir(id);
        return ResponseEntity.noContent().build();
    }
}
