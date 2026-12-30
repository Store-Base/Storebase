package com.storebase.controller;

import com.storebase.model.RastreamentoEntrega.*;
import com.storebase.service.RastreamentoPublicoService;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Acompanhamento público")
@RestController
public class RastreamentoPublicoController {
    private final RastreamentoPublicoService service;
    public RastreamentoPublicoController(RastreamentoPublicoService service) { this.service = service; }

    /** O segredo vai no corpo, não na URL, e a resposta não pode ser armazenada em cache. */
    @PostMapping("/rastreamento-publico/consultar")
    public ResponseEntity<Publico> consultar(@RequestBody(required = false) Consulta consulta) {
        var resultado = service.consultar(consulta == null ? null : consulta.token());
        return resultado.map(p -> ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(p))
                .orElseGet(() -> ResponseEntity.notFound().cacheControl(CacheControl.noStore()).build());
    }
}
