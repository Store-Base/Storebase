package com.storebase.controller;

import com.storebase.model.DocumentoVeiculo;
import com.storebase.model.DocumentoVeiculo.*;
import com.storebase.security.Acesso;
import com.storebase.service.DocumentoVeiculoService;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "Frota")
@RestController
@RequestMapping("/frota/vencimentos")
@PreAuthorize(Acesso.VENCIMENTOS_FROTA)
public class DocumentoVeiculoController {
    private final DocumentoVeiculoService service;
    public DocumentoVeiculoController(DocumentoVeiculoService service) { this.service = service; }

    @GetMapping("/opcoes")
    public List<VeiculoOpcao> opcoes() { return service.opcoes(); }

    @GetMapping
    public Painel painel(@RequestParam(required = false) Integer veiculoId, @RequestParam(defaultValue = "30") int dias,
                         @RequestParam(defaultValue = "false") boolean historico) {
        return service.painel(veiculoId, dias, historico);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public DocumentoVeiculo cadastrar(@RequestBody Entrada entrada) { return service.cadastrar(entrada); }

    @PutMapping("/{id}")
    public DocumentoVeiculo atualizar(@PathVariable int id, @RequestBody Entrada entrada) { return service.atualizar(id, entrada); }

    @PostMapping("/{id}/renovar")
    @ResponseStatus(HttpStatus.CREATED)
    public DocumentoVeiculo renovar(@PathVariable int id, @RequestBody Entrada entrada) { return service.renovar(id, entrada); }

    @PostMapping("/{id}/arquivar")
    public DocumentoVeiculo arquivar(@PathVariable int id, @RequestBody Arquivamento entrada) { return service.arquivar(id, entrada); }
}
