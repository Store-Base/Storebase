package com.storebase.controller;

import com.storebase.model.FormaPagamento;
import com.storebase.security.Acesso;
import com.storebase.service.FormaPagamentoService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/formas-pagamento")
@PreAuthorize(Acesso.CONFIGURACOES)
public class FormaPagamentoController {

    @Autowired
    private FormaPagamentoService formaService;

    /** Traz tambem as desativadas, para mostrar o nome nas vendas antigas. */
    @GetMapping
    @PreAuthorize(Acesso.TODOS)
    public List<FormaPagamento> listar() {
        return formaService.listar();
    }

    @PostMapping
    public ResponseEntity<FormaPagamento> cadastrar(@RequestBody FormaPagamento forma) {
        return ResponseEntity.status(201).body(formaService.cadastrar(forma));
    }

    @PutMapping("/{codigo}")
    public ResponseEntity<Void> atualizar(@PathVariable String codigo, @RequestBody FormaPagamento forma) {
        formaService.atualizar(codigo, forma);
        return ResponseEntity.noContent().build();
    }
}
