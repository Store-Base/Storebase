package com.storebase.controller;

import com.storebase.model.AvisoEstoque;
import com.storebase.security.Acesso;
import com.storebase.service.AvisoEstoqueService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/configuracoes/aviso-estoque")
@PreAuthorize(Acesso.CONFIGURACOES)
public class AvisoEstoqueController {

    @Autowired
    private AvisoEstoqueService avisoService;

    @GetMapping
    public AvisoEstoque.Situacao buscar() {
        return avisoService.buscar();
    }

    @PutMapping
    public ResponseEntity<Void> salvar(@RequestBody AvisoEstoque.Entrada entrada) {
        avisoService.salvar(entrada);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/testar")
    public ResponseEntity<Void> testar() {
        avisoService.enviarTeste();
        return ResponseEntity.noContent().build();
    }
}
