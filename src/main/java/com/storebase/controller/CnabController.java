package com.storebase.controller;

import com.storebase.model.Boleto;
import com.storebase.model.Cnab;
import com.storebase.security.Acesso;
import com.storebase.service.CnabService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** Remessa e retorno com o banco simulado. */
@RestController
@RequestMapping("/cnab")
@PreAuthorize(Acesso.CNAB)
public class CnabController {

    @Autowired
    private CnabService service;

    @GetMapping("/remessas")
    public List<Cnab.Remessa> listar() {
        return service.listar();
    }

    @GetMapping("/pendentes")
    public List<Boleto.Titulo> pendentes() {
        return service.pendentes();
    }

    @PostMapping("/remessas")
    public ResponseEntity<Cnab.Arquivo> gerar(@RequestBody Cnab.NovaRemessa remessa, Authentication auth) {
        return ResponseEntity.status(201).body(service.gerar(remessa, Integer.parseInt(auth.getName())));
    }

    @GetMapping("/remessas/{id}/arquivo")
    public Cnab.Arquivo arquivo(@PathVariable int id) {
        return service.baixarRemessa(id);
    }

    @GetMapping("/remessas/{id}/boletos")
    public List<Boleto.Titulo> titulos(@PathVariable int id) {
        return service.titulos(id);
    }

    @PostMapping("/remessas/{id}/retorno-simulado")
    public Cnab.Arquivo simularRetorno(@PathVariable int id, @RequestBody Cnab.Pagamentos pagamentos) {
        return service.simularRetorno(id, pagamentos);
    }

    @PostMapping("/retornos")
    public Cnab.Retorno importar(@RequestBody Map<String, String> corpo, Authentication auth) {
        return service.importar(corpo.get("conteudo"), Integer.parseInt(auth.getName()));
    }
}
