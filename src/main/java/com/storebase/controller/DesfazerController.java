package com.storebase.controller;

import com.storebase.model.Historico;
import com.storebase.security.Acesso;
import com.storebase.service.DesfazerService;
import com.storebase.util.UsuarioAtual;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
public class DesfazerController {

    @Autowired
    private DesfazerService service;

    /** Cada um so desfaz o que acabou de fazer. */
    @PostMapping("/desfazer/{id}")
    @PreAuthorize(Acesso.TODOS)
    public ResponseEntity<Void> desfazer(@PathVariable long id) {
        service.desfazer(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/historico-configuracoes")
    @PreAuthorize(Acesso.CONFIGURACOES)
    public List<Historico.Mudanca> configuracoes(Authentication usuario) {
        return service.configuracoes(UsuarioAtual.ehAdministrador(usuario));
    }

    @PostMapping("/historico-configuracoes/{id}/voltar")
    @PreAuthorize(Acesso.CONFIGURACOES)
    public ResponseEntity<Void> voltar(@PathVariable long id, @RequestBody Historico.Volta volta,
                                       Authentication usuario) {
        service.voltar(id, volta.motivo(), UsuarioAtual.ehAdministrador(usuario));
        return ResponseEntity.noContent().build();
    }
}
