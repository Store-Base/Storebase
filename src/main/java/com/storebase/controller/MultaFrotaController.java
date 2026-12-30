package com.storebase.controller;

import com.storebase.model.MultaFrota;
import com.storebase.model.MultaFrota.*;
import com.storebase.security.Acesso;
import com.storebase.service.MultaFrotaService;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@Tag(name = "Frota")
@RestController
@RequestMapping("/frota/multas")
@PreAuthorize(Acesso.MULTAS_FROTA)
public class MultaFrotaController {
    private final MultaFrotaService service;
    public MultaFrotaController(MultaFrotaService service) { this.service = service; }

    @GetMapping("/opcoes")
    public Opcoes opcoes() { return service.opcoes(); }
    @GetMapping
    public Painel painel(@RequestParam(required = false) Integer veiculoId, @RequestParam LocalDate inicio, @RequestParam LocalDate fim) {
        return service.painel(veiculoId, inicio, fim);
    }
    @GetMapping("/{id}/historico")
    public List<Evento> historico(@PathVariable int id) { return service.historico(id); }
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public MultaFrota cadastrar(@RequestBody Entrada entrada) { return service.cadastrar(entrada); }
    @PutMapping("/{id}")
    public MultaFrota atualizar(@PathVariable int id, @RequestBody Entrada entrada) { return service.atualizar(id, entrada); }
    @PostMapping("/{id}/andamento")
    public MultaFrota andamento(@PathVariable int id, @RequestBody Andamento entrada) { return service.andamento(id, entrada); }
}
