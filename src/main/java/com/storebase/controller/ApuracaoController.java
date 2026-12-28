package com.storebase.controller;

import com.storebase.model.Apuracao;
import com.storebase.security.Acesso;
import com.storebase.service.ApuracaoService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@RequestMapping("/apuracao")
@PreAuthorize(Acesso.APURACAO)
public class ApuracaoController {

    @Autowired
    private ApuracaoService apuracaoService;

    /** @param mes qualquer dia do mes */
    @GetMapping
    public Apuracao.Mes apurar(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate mes) {
        return apuracaoService.apurar(mes);
    }

    @PostMapping("/ajustes")
    public ResponseEntity<Void> incluirAjuste(@RequestBody Apuracao.NovoAjuste ajuste, Authentication usuario) {
        apuracaoService.incluirAjuste(ajuste, Integer.parseInt(usuario.getName()));
        return ResponseEntity.status(201).build();
    }

    @DeleteMapping("/ajustes/{id}")
    public ResponseEntity<Void> excluirAjuste(@PathVariable int id) {
        apuracaoService.excluirAjuste(id);
        return ResponseEntity.noContent().build();
    }
}
