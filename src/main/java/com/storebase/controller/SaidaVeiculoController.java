package com.storebase.controller;

import com.storebase.model.SaidaVeiculo;
import com.storebase.model.SaidaVeiculo.*;
import com.storebase.security.Acesso;
import com.storebase.service.SaidaVeiculoService;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

@Tag(name = "Frota")
@RestController
@RequestMapping("/frota/saidas")
@PreAuthorize(Acesso.SAIDAS_FROTA)
public class SaidaVeiculoController {
    private final SaidaVeiculoService service;
    public SaidaVeiculoController(SaidaVeiculoService service) { this.service = service; }

    @GetMapping("/opcoes")
    public Opcoes opcoes() { return service.opcoes(); }

    @GetMapping
    public Painel painel(@RequestParam(required = false) Integer veiculoId, @RequestParam LocalDate inicio, @RequestParam LocalDate fim) {
        return service.painel(veiculoId, inicio, fim);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SaidaVeiculo registrar(@RequestBody Entrada entrada) { return service.registrar(entrada); }

    @PutMapping("/{id}")
    public SaidaVeiculo atualizar(@PathVariable int id, @RequestBody Edicao entrada) { return service.atualizar(id, entrada); }

    @PostMapping("/{id}/retorno")
    public SaidaVeiculo retornar(@PathVariable int id, @RequestBody Retorno entrada) { return service.retornar(id, entrada); }

    @PostMapping("/{id}/cancelar")
    public SaidaVeiculo cancelar(@PathVariable int id, @RequestBody Cancelamento entrada) { return service.cancelar(id, entrada); }
}
