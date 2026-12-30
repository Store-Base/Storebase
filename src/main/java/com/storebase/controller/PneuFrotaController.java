package com.storebase.controller;

import com.storebase.model.PneuFrota;
import com.storebase.model.PneuFrota.*;
import com.storebase.security.Acesso;
import com.storebase.service.PneuFrotaService;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "Frota")
@RestController
@RequestMapping("/frota/pneus")
@PreAuthorize(Acesso.PNEUS_FROTA)
public class PneuFrotaController {
    private final PneuFrotaService service;
    public PneuFrotaController(PneuFrotaService service) { this.service = service; }
    @GetMapping
    public Painel painel() { return service.painel(); }
    @GetMapping("/opcoes")
    public List<VeiculoOpcao> opcoes() { return service.opcoes(); }
    @GetMapping("/{id}/historico")
    public List<Evento> historico(@PathVariable int id) { return service.historico(id); }
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PneuFrota cadastrar(@RequestBody Entrada entrada) { return service.cadastrar(entrada); }
    @PutMapping("/{id}")
    public PneuFrota editar(@PathVariable int id, @RequestBody Entrada entrada) { return service.editar(id, entrada); }
    @PostMapping("/{id}/inspecao")
    public PneuFrota inspecao(@PathVariable int id, @RequestBody Inspecao entrada) { return service.inspecionar(id, entrada); }
    @PostMapping("/{id}/instalar")
    public PneuFrota instalar(@PathVariable int id, @RequestBody Instalacao entrada) { return service.instalar(id, entrada); }
    @PostMapping("/{id}/retirar")
    public PneuFrota retirar(@PathVariable int id, @RequestBody Retirada entrada) { return service.retirar(id, entrada); }
    @PostMapping("/{id}/rodizio")
    public PneuFrota rodizio(@PathVariable int id, @RequestBody Rodizio entrada) { return service.rodizio(id, entrada); }
    @PostMapping("/{id}/descartar")
    public PneuFrota descartar(@PathVariable int id, @RequestBody Descarte entrada) { return service.descartar(id, entrada); }
}
