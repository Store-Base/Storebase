package com.storebase.controller;

import com.storebase.model.Aparencia;
import com.storebase.security.Acesso;
import com.storebase.service.AparenciaService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/aparencia")
public class AparenciaController {

    @Autowired
    private AparenciaService service;

    @GetMapping
    @PreAuthorize(Acesso.TODOS)
    public Aparencia buscar() {
        return service.buscar();
    }

    @PutMapping
    @PreAuthorize(Acesso.CONFIGURACOES)
    public Aparencia salvar(@RequestBody Aparencia aparencia) {
        service.salvar(aparencia);
        return service.buscar();
    }
}
