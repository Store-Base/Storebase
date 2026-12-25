package com.storebase.controller;

import com.storebase.repository.LayoutListaRepository;
import com.storebase.security.Acesso;
import com.storebase.util.TextoUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/** Colunas, ordem e largura de cada lista, de quem esta logado. */
@RestController
@RequestMapping("/layout-listas")
@PreAuthorize(Acesso.TODOS)
public class LayoutListaController {

    @Autowired
    private LayoutListaRepository repository;

    public record Layout(String lista, String colunas) {
    }

    @GetMapping
    public Map<String, String> meus(Authentication usuario) {
        return repository.daPessoa(Integer.parseInt(usuario.getName()));
    }

    @PutMapping
    public ResponseEntity<Void> gravar(@RequestBody Layout layout, Authentication usuario) {
        String lista = TextoUtil.limitar(layout.lista(), 80);
        String colunas = TextoUtil.limitar(layout.colunas(), 4000);
        if (lista == null || colunas == null) {
            throw new IllegalArgumentException("Informe a lista e as colunas.");
        }
        repository.gravar(Integer.parseInt(usuario.getName()), lista, colunas);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping
    public ResponseEntity<Void> voltarAoPadrao(@RequestParam String lista, Authentication usuario) {
        repository.apagar(Integer.parseInt(usuario.getName()), lista);
        return ResponseEntity.noContent().build();
    }
}
