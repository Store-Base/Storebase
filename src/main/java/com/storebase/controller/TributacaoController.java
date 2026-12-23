package com.storebase.controller;

import com.storebase.model.RegraTributaria;
import com.storebase.security.Acesso;
import com.storebase.service.MatrizTributariaService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/tributos/matriz")
@PreAuthorize(Acesso.MATRIZ_TRIBUTARIA)
public class TributacaoController {

    @Autowired
    private MatrizTributariaService matrizService;

    @GetMapping
    public List<RegraTributaria> listar(@RequestParam(required = false) String ncm,
                                        @RequestParam(required = false) String uf) {
        return matrizService.listar(ncm, uf);
    }

    /** A regra que uma venda usaria nessa data e nesse destino. */
    @GetMapping("/vigente")
    public ResponseEntity<Object> buscarVigente(
            @RequestParam String ncm,
            @RequestParam String uf,
            @RequestParam(required = false) String codigoIbge,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate data) {
        return matrizService.buscarVigente(ncm, uf, codigoIbge, data)
                .<ResponseEntity<Object>>map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.status(404)
                        .body(Map.of("message", "Nenhuma regra vigente para esse NCM e destino.")));
    }

    @PostMapping
    public ResponseEntity<Void> cadastrar(@RequestBody RegraTributaria regra) {
        matrizService.cadastrar(regra);
        return ResponseEntity.status(201).build();
    }

    @PutMapping("/{id}")
    public ResponseEntity<Void> atualizar(@PathVariable long id, @RequestBody RegraTributaria regra) {
        matrizService.atualizar(id, regra);
        return ResponseEntity.noContent().build();
    }
}
