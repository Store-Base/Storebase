package com.storebase.controller;

import com.storebase.model.RecursosVenda;
import com.storebase.security.Acesso;
import com.storebase.service.RecursosVendaService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/configuracoes/recursos-venda")
public class RecursosVendaController {

    @Autowired
    private RecursosVendaService service;

    @GetMapping
    @PreAuthorize(Acesso.TODOS)
    public RecursosVenda buscar() {
        return service.buscar();
    }

    @PutMapping
    @PreAuthorize(Acesso.CONFIGURACOES)
    public RecursosVenda salvar(@RequestBody RecursosVenda recursos) {
        return service.salvar(recursos);
    }
}
