package com.storebase.controller;

import com.storebase.model.DevolucaoFornecedor;
import com.storebase.security.Acesso;
import com.storebase.service.DevolucaoFornecedorService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;

@RestController
public class DevolucaoFornecedorController {

    @Autowired
    private DevolucaoFornecedorService service;

    public record UsoDeCredito(BigDecimal valor) {
    }

    @GetMapping("/devolucoes-fornecedor")
    @PreAuthorize(Acesso.DEVOLUCAO_FORNECEDOR)
    public List<DevolucaoFornecedor> listar() {
        return service.listar();
    }

    @GetMapping("/devolucoes-fornecedor/{id}")
    @PreAuthorize(Acesso.DEVOLUCAO_FORNECEDOR)
    public DevolucaoFornecedor buscar(@PathVariable int id) {
        return service.buscarPorId(id);
    }

    @GetMapping("/devolucoes-fornecedor/entrada/{entradaId}")
    @PreAuthorize(Acesso.DEVOLUCAO_FORNECEDOR)
    public DevolucaoFornecedor.Disponivel disponivel(@PathVariable int entradaId) {
        return service.disponivel(entradaId);
    }

    @PostMapping("/devolucoes-fornecedor")
    @PreAuthorize(Acesso.DEVOLUCAO_FORNECEDOR)
    public ResponseEntity<DevolucaoFornecedor> registrar(@RequestBody DevolucaoFornecedor.Pedido pedido,
                                                         Authentication usuario) {
        return ResponseEntity.status(201).body(service.registrar(pedido, Integer.parseInt(usuario.getName())));
    }

    @GetMapping("/devolucoes-fornecedor/creditos")
    @PreAuthorize(Acesso.DEVOLUCAO_FORNECEDOR + " or " + Acesso.CONTAS_PAGAR)
    public List<DevolucaoFornecedor.Credito> creditos() {
        return service.creditos();
    }

    @PostMapping("/contas-pagar/{id}/usar-credito")
    @PreAuthorize(Acesso.CONTAS_PAGAR)
    public ResponseEntity<Void> usarCredito(@PathVariable int id, @RequestBody UsoDeCredito pedido,
                                            Authentication usuario) {
        service.usarCredito(id, pedido.valor(), Integer.parseInt(usuario.getName()));
        return ResponseEntity.status(201).build();
    }
}
