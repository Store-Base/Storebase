package com.storebase.controller;

import com.storebase.model.Abastecimento;
import com.storebase.model.Abastecimento.*;
import com.storebase.security.Acesso;
import com.storebase.service.AbastecimentoService;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

@Tag(name = "Frota")
@RestController
@RequestMapping("/frota/abastecimentos")
@PreAuthorize(Acesso.ABASTECIMENTOS)
public class AbastecimentoController {
    private final AbastecimentoService service;
    public AbastecimentoController(AbastecimentoService service) { this.service = service; }

    @GetMapping("/opcoes")
    public Opcoes opcoes() { return service.opcoes(); }

    @GetMapping
    public Historico historico(@RequestParam int veiculoId, @RequestParam LocalDate inicio, @RequestParam LocalDate fim) {
        return service.historico(veiculoId, inicio, fim);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Abastecimento cadastrar(@RequestBody Entrada entrada) { return service.cadastrar(entrada); }

    @PostMapping("/{id}/cancelar")
    public Abastecimento cancelar(@PathVariable int id, @RequestBody Cancelamento entrada) {
        return service.cancelar(id, entrada);
    }
}
