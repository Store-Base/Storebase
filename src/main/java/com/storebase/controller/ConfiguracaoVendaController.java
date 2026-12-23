package com.storebase.controller;

import com.storebase.model.ConfiguracaoVenda;
import com.storebase.security.Acesso;
import com.storebase.service.DescontoService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/configuracoes/venda")
public class ConfiguracaoVendaController {

    @Autowired
    private DescontoService descontoService;

    @GetMapping
    @PreAuthorize(Acesso.TODOS)
    public ConfiguracaoVenda buscar() {
        return descontoService.buscarConfiguracao();
    }

    @PutMapping
    @PreAuthorize(Acesso.CONFIGURACOES)
    public ResponseEntity<Void> salvar(@RequestBody ConfiguracaoVenda configuracao) {
        descontoService.salvarConfiguracao(configuracao);
        return ResponseEntity.noContent().build();
    }
}
