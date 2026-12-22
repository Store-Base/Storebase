package com.storebase.controller;

import com.storebase.model.Emitente;
import com.storebase.service.EmitenteService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/emitente")
public class EmitenteController {

    @Autowired
    private EmitenteService emitenteService;

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMINISTRADOR','VENDEDOR','GERENTE_ESTOQUE')")
    public ResponseEntity<Object> buscar() {
        return emitenteService.buscar()
                .<ResponseEntity<Object>>map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.status(404)
                        .body(Map.of("message", "Os dados da loja ainda não foram cadastrados.")));
    }

    @PutMapping
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    public ResponseEntity<Void> salvar(@RequestBody Emitente emitente) {
        emitenteService.salvar(emitente);
        return ResponseEntity.noContent().build();
    }
}
