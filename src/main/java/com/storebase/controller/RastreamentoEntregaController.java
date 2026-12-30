package com.storebase.controller;

import com.storebase.model.RastreamentoEntrega.*;
import com.storebase.security.Acesso;
import com.storebase.service.RastreamentoEntregaService;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@Tag(name = "Frota")
@RestController
@RequestMapping("/frota/rastreamento")
@PreAuthorize(Acesso.RASTREAMENTO_FROTA)
public class RastreamentoEntregaController {
    private final RastreamentoEntregaService service;
    public RastreamentoEntregaController(RastreamentoEntregaService service) { this.service = service; }

    @GetMapping
    public Painel painel(@RequestParam LocalDate inicio, @RequestParam LocalDate fim) { return service.painel(inicio, fim); }
    @GetMapping("/{entrega}/posicoes")
    public List<Posicao> historico(@PathVariable int entrega) { return service.historico(entrega); }
    @PostMapping("/{entrega}/posicoes")
    @ResponseStatus(HttpStatus.CREATED)
    public Posicao registrar(@PathVariable int entrega, @RequestBody Entrada entrada) { return service.registrar(entrega, entrada); }
    @PostMapping("/{entrega}/posicoes/{id}/cancelar")
    public Posicao cancelar(@PathVariable int entrega, @PathVariable int id, @RequestBody Cancelamento c) { return service.cancelar(entrega, id, c); }
    @PostMapping("/{entrega}/link")
    public ResponseEntity<LinkCriado> gerar(@PathVariable int entrega, @RequestBody GerarLink g) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(service.gerar(entrega, g));
    }
    @DeleteMapping("/{entrega}/link")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void revogar(@PathVariable int entrega) { service.revogar(entrega); }
}
