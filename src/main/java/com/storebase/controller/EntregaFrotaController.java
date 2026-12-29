package com.storebase.controller;

import com.storebase.model.EntregaFrota;
import com.storebase.model.EntregaFrota.*;
import com.storebase.security.Acesso;
import com.storebase.service.EntregaFrotaService;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@Tag(name = "Frota")
@RestController
@RequestMapping("/frota/entregas")
@PreAuthorize(Acesso.ENTREGAS_FROTA)
public class EntregaFrotaController {
    private final EntregaFrotaService service;
    public EntregaFrotaController(EntregaFrotaService service) { this.service = service; }

    @GetMapping
    public Painel painel(@RequestParam LocalDate inicio, @RequestParam LocalDate fim) { return service.painel(inicio, fim); }
    @GetMapping("/viagens")
    public List<Viagem> viagens() { return service.viagens(); }
    @GetMapping("/venda/{id}")
    public Venda venda(@PathVariable int id) { return service.venda(id); }
    @GetMapping("/{id}/historico")
    public List<Evento> historico(@PathVariable int id) { return service.historico(id); }
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public EntregaFrota registrar(@RequestBody Entrada e) { return service.registrar(e); }
    @PutMapping("/{id}")
    public EntregaFrota programar(@PathVariable int id, @RequestBody Entrada e) { return service.programar(id, e); }
    @PostMapping("/{id}/despachar")
    public EntregaFrota despachar(@PathVariable int id, @RequestBody Despacho d) { return service.despachar(id, d); }
    @PostMapping("/{id}/concluir")
    public EntregaFrota concluir(@PathVariable int id, @RequestBody Registro r) { return service.concluir(id, r); }
    @PostMapping("/{id}/falhar")
    public EntregaFrota falhar(@PathVariable int id, @RequestBody Registro r) { return service.falhar(id, r); }
    @PostMapping("/{id}/cancelar")
    public EntregaFrota cancelar(@PathVariable int id, @RequestBody Registro r) { return service.cancelar(id, r); }
}
