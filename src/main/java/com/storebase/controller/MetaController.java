package com.storebase.controller;

import com.storebase.model.MetasDoMes;
import com.storebase.security.Acesso;
import com.storebase.service.MetaService;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.YearMonth;

@RestController
@RequestMapping("/metas")
public class MetaController {

    @Autowired
    private MetaService metaService;

    @Operation(summary = "A meta deste mes de quem esta no token, e quanto ja vendeu")
    @GetMapping("/minha")
    @PreAuthorize(Acesso.TODOS)
    public MetasDoMes.Minha buscarMinha(Authentication auth) {
        return metaService.buscarMinha(Integer.parseInt(auth.getName()));
    }

    @Operation(summary = "Metas da loja e dos funcionarios no mes (AAAA-MM)")
    @GetMapping("/{mes}")
    @PreAuthorize(Acesso.METAS)
    public MetasDoMes buscar(@PathVariable YearMonth mes) {
        return metaService.buscar(mes);
    }

    @PutMapping("/{mes}")
    @PreAuthorize(Acesso.METAS)
    public ResponseEntity<Void> salvar(@PathVariable YearMonth mes, @RequestBody MetasDoMes.Entrada entrada) {
        metaService.salvar(mes, entrada);
        return ResponseEntity.noContent().build();
    }
}
