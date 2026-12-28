package com.storebase.controller;

import com.storebase.model.EtapaOrdem;
import com.storebase.security.Acesso;
import com.storebase.service.EtapaOrdemService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/etapas-ordem")
public class EtapaOrdemController {

    @Autowired
    private EtapaOrdemService service;

    @GetMapping
    @PreAuthorize(Acesso.LER_ETAPAS_ORDEM)
    public List<EtapaOrdem> listar() {
        return service.listar();
    }

    @PutMapping
    @PreAuthorize(Acesso.MODELOS_ORDEM)
    public ResponseEntity<Void> salvar(@RequestBody List<EtapaOrdem> etapas) {
        service.salvar(etapas);
        return ResponseEntity.noContent().build();
    }
}
