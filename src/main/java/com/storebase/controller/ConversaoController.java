package com.storebase.controller;

import com.storebase.model.Conversao;
import com.storebase.security.Acesso;
import com.storebase.service.ConversaoService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
public class ConversaoController {

    @Autowired
    private ConversaoService service;

    @GetMapping("/produtos/{id}/conversoes")
    @PreAuthorize(Acesso.LER_PRODUTOS + " or " + Acesso.DEVOLUCAO_FORNECEDOR)
    public List<Conversao> listar(@PathVariable int id) {
        return service.listar(id);
    }

    @PutMapping("/produtos/{id}/conversoes")
    @PreAuthorize(Acesso.PRODUTOS)
    public void salvar(@PathVariable int id, @RequestBody List<Conversao> conversoes) {
        service.salvar(id, conversoes);
    }
}
