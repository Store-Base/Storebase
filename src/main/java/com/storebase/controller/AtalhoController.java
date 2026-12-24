package com.storebase.controller;

import com.storebase.model.Atalho;
import com.storebase.security.Acesso;
import com.storebase.service.AtalhoService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/atalhos")
public class AtalhoController {

    @Autowired
    private AtalhoService atalhoService;

    @GetMapping
    @PreAuthorize(Acesso.TODOS)
    public List<Atalho> listar() {
        return atalhoService.listar();
    }

    @PutMapping
    @PreAuthorize(Acesso.ATALHOS)
    public List<Atalho> salvar(@RequestBody Map<String, String> teclas) {
        atalhoService.salvar(teclas);
        return atalhoService.listar();
    }
}
