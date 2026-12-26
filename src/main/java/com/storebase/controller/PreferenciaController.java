package com.storebase.controller;

import com.storebase.model.Preferencias;
import com.storebase.security.Acesso;
import com.storebase.service.PreferenciaService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/preferencias")
@PreAuthorize(Acesso.TODOS)
public class PreferenciaController {

    @Autowired
    private PreferenciaService service;

    @GetMapping
    public ResponseEntity<Preferencias> minhas() {
        return service.minhas().map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.noContent().build());
    }

    @PutMapping
    public Preferencias gravar(@RequestBody Preferencias preferencias) {
        return service.gravar(preferencias);
    }
}
