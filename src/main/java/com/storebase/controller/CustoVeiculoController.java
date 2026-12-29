package com.storebase.controller;

import com.storebase.model.CustoVeiculo.*;
import com.storebase.security.Acesso;
import com.storebase.service.CustoVeiculoService;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@Tag(name = "Frota")
@RestController
@RequestMapping("/frota/custos")
@PreAuthorize(Acesso.CUSTOS_FROTA)
public class CustoVeiculoController {
    private final CustoVeiculoService service;
    public CustoVeiculoController(CustoVeiculoService service) { this.service = service; }

    @GetMapping("/opcoes")
    public List<VeiculoOpcao> opcoes() { return service.opcoes(); }

    @GetMapping
    public Painel painel(@RequestParam(required = false) Integer veiculoId, @RequestParam LocalDate inicio,
                         @RequestParam LocalDate fim) {
        return service.painel(veiculoId, inicio, fim);
    }

    @GetMapping("/fipe/consulta")
    public List<CotacaoFipe> consultarFipe(@RequestParam String codigo,
                                           @RequestParam(required = false) Integer ano) {
        return service.consultarFipe(codigo, ano);
    }

    @PostMapping("/fipe")
    @ResponseStatus(HttpStatus.CREATED)
    public AvaliacaoFipe registrarFipe(@RequestBody EntradaFipe entrada) { return service.registrarFipe(entrada); }

    @PostMapping("/fipe/{id}/cancelar")
    public AvaliacaoFipe cancelarFipe(@PathVariable int id, @RequestBody CancelamentoFipe entrada) {
        return service.cancelarFipe(id, entrada);
    }
}
