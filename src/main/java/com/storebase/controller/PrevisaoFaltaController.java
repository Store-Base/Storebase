package com.storebase.controller;

import com.storebase.model.Analise.PrazoFornecedor;
import com.storebase.model.Analise.Previsao;
import com.storebase.security.Acesso;
import com.storebase.service.PrevisaoFaltaService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/previsao-falta")
@PreAuthorize(Acesso.PREVISAO_FALTA)
public class PrevisaoFaltaController {

    @Autowired
    private PrevisaoFaltaService service;

    @GetMapping
    public List<Previsao> prever(@RequestParam(defaultValue = "90") int periodo,
                                 @RequestParam(defaultValue = "30") int cobertura,
                                 @RequestParam(defaultValue = "7") int prazo) {
        return service.prever(periodo, cobertura, prazo);
    }

    @PutMapping("/fornecedores/{id}/prazo")
    public ResponseEntity<Void> gravarPrazo(@PathVariable int id, @RequestBody PrazoFornecedor prazo) {
        service.gravarPrazo(id, prazo.dias());
        return ResponseEntity.noContent().build();
    }
}
