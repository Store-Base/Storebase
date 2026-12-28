package com.storebase.controller;

import com.storebase.model.Adiantamento;
import com.storebase.security.Acesso;
import com.storebase.service.AdiantamentoService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/adiantamentos")
@PreAuthorize(Acesso.ADIANTAMENTOS)
public class AdiantamentoController {

    @Autowired
    private AdiantamentoService service;

    @GetMapping("/clientes")
    public Adiantamento.Situacao clientes() {
        return service.clientes();
    }

    @GetMapping("/fornecedores")
    public Adiantamento.Situacao fornecedores() {
        return service.fornecedores();
    }

    @PostMapping("/clientes/{id}")
    public ResponseEntity<Void> receber(@PathVariable int id, @RequestBody Adiantamento.Pedido pedido,
                                        Authentication usuario) {
        service.receberDoCliente(id, pedido, Integer.parseInt(usuario.getName()));
        return ResponseEntity.status(201).build();
    }

    @PostMapping("/clientes/{id}/devolver")
    public ResponseEntity<Void> devolver(@PathVariable int id, @RequestBody Adiantamento.Pedido pedido,
                                         Authentication usuario) {
        service.devolverAoCliente(id, pedido, Integer.parseInt(usuario.getName()));
        return ResponseEntity.status(201).build();
    }

    @PostMapping("/fornecedores/{id}")
    public ResponseEntity<Void> pagar(@PathVariable int id, @RequestBody Adiantamento.Pedido pedido,
                                      Authentication usuario) {
        service.pagarAoFornecedor(id, pedido, Integer.parseInt(usuario.getName()));
        return ResponseEntity.status(201).build();
    }

    @PostMapping("/fornecedores/{id}/devolver")
    public ResponseEntity<Void> receberDeVolta(@PathVariable int id, @RequestBody Adiantamento.Pedido pedido,
                                               Authentication usuario) {
        service.receberDoFornecedor(id, pedido, Integer.parseInt(usuario.getName()));
        return ResponseEntity.status(201).build();
    }
}
