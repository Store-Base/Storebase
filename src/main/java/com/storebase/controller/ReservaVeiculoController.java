package com.storebase.controller;

import com.storebase.model.ReservaVeiculo;
import com.storebase.model.ReservaVeiculo.*;
import com.storebase.security.Acesso;
import com.storebase.service.ReservaVeiculoService;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@Tag(name = "Frota")
@RestController
@RequestMapping("/frota/reservas")
@PreAuthorize(Acesso.RESERVAS_FROTA)
public class ReservaVeiculoController {
    private final ReservaVeiculoService service;
    public ReservaVeiculoController(ReservaVeiculoService service) { this.service = service; }
    @GetMapping("/opcoes")
    public Opcoes opcoes() { return service.opcoes(); }
    @GetMapping
    public Painel painel(@RequestParam LocalDate inicio, @RequestParam LocalDate fim) { return service.painel(inicio, fim); }
    @GetMapping("/{id}/historico")
    public List<Evento> historico(@PathVariable int id) { return service.historico(id); }
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ReservaVeiculo registrar(@RequestBody Entrada e) { return service.registrar(e); }
    @PutMapping("/{id}")
    public ReservaVeiculo atualizar(@PathVariable int id, @RequestBody Edicao e) { return service.atualizar(id, e); }
    @PostMapping("/{id}/cancelar")
    public ReservaVeiculo cancelar(@PathVariable int id, @RequestBody Cancelamento c) { return service.cancelar(id, c); }
}
