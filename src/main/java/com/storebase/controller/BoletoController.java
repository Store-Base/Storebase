package com.storebase.controller;

import com.storebase.model.Boleto;
import com.storebase.model.ContaReceber;
import com.storebase.security.Acesso;
import com.storebase.service.BoletoService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** Boletos simulados: sem valor para pagamento. */
@RestController
@RequestMapping("/boletos")
@PreAuthorize(Acesso.BOLETOS)
public class BoletoController {

    @Autowired
    private BoletoService service;

    @GetMapping
    public List<Boleto.Titulo> listar() {
        return service.listar();
    }

    @GetMapping("/disponiveis")
    public List<ContaReceber> disponiveis() {
        return service.disponiveis();
    }

    @PostMapping
    public ResponseEntity<Map<String, List<Integer>>> emitir(@RequestBody Boleto.Emissao emissao, Authentication auth) {
        return ResponseEntity.status(201)
                .body(Map.of("ids", service.emitir(emissao, Integer.parseInt(auth.getName()))));
    }

    @PostMapping("/{id}/cancelar")
    public ResponseEntity<Void> cancelar(@PathVariable int id) {
        service.cancelar(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/receber")
    public ResponseEntity<Void> receber(@PathVariable int id, @RequestBody Boleto.Recebimento dados,
                                        Authentication auth) {
        service.receber(id, dados, Integer.parseInt(auth.getName()));
        return ResponseEntity.status(201).build();
    }

    @GetMapping("/configuracao")
    public Boleto.Configuracao configuracao() {
        return service.configuracao();
    }

    @PutMapping("/configuracao")
    public ResponseEntity<Void> salvarConfiguracao(@RequestBody Boleto.Configuracao configuracao) {
        service.salvarConfiguracao(configuracao);
        return ResponseEntity.noContent().build();
    }
}
