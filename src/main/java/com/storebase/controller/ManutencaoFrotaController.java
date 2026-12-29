package com.storebase.controller;

import com.storebase.model.ManutencaoFrota;
import com.storebase.model.ManutencaoFrota.*;
import com.storebase.security.Acesso;
import com.storebase.service.ManutencaoFrotaService;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@Tag(name = "Frota")
@RestController
@RequestMapping("/frota/manutencoes")
@PreAuthorize(Acesso.MANUTENCOES_FROTA)
public class ManutencaoFrotaController {
    private final ManutencaoFrotaService service;
    public ManutencaoFrotaController(ManutencaoFrotaService service) { this.service = service; }

    @GetMapping("/opcoes")
    public List<VeiculoOpcao> opcoes() { return service.opcoes(); }

    @GetMapping
    public Painel painel(@RequestParam(required = false) Integer veiculoId, @RequestParam LocalDate inicio, @RequestParam LocalDate fim) {
        return service.painel(veiculoId, inicio, fim);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ManutencaoFrota cadastrar(@RequestBody Entrada entrada) { return service.cadastrar(entrada); }

    @PutMapping("/{id}")
    public ManutencaoFrota atualizar(@PathVariable int id, @RequestBody Entrada entrada) { return service.atualizar(id, entrada); }

    @PostMapping("/{id}/cancelar")
    public ManutencaoFrota cancelar(@PathVariable int id, @RequestBody Cancelamento entrada) { return service.cancelar(id, entrada); }
}
