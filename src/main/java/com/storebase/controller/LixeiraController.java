package com.storebase.controller;

import com.storebase.model.Lixeira.Item;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.security.Acesso;
import com.storebase.service.LixeiraService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/lixeira")
@PreAuthorize(Acesso.LIXEIRA)
public class LixeiraController {

    @Autowired
    private LixeiraService lixeiraService;

    @GetMapping
    public List<Item> listar() {
        return lixeiraService.listar();
    }

    @PostMapping("/{entidade}/{id}/restaurar")
    public ResponseEntity<Void> restaurar(@PathVariable Entidade entidade, @PathVariable int id) {
        lixeiraService.restaurar(entidade, id);
        return ResponseEntity.noContent().build();
    }
}
