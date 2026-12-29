package com.storebase.controller;

import com.storebase.model.PosicaoFrota;
import com.storebase.model.PosicaoFrota.*;
import com.storebase.model.DadosPublicos.Malha;
import com.storebase.security.Acesso;
import com.storebase.service.PosicaoFrotaService;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "Frota")
@RestController
@RequestMapping("/frota/mapa")
@PreAuthorize(Acesso.MAPA_FROTA)
public class PosicaoFrotaController {
    private final PosicaoFrotaService service;
    public PosicaoFrotaController(PosicaoFrotaService service) { this.service = service; }

    @GetMapping
    public List<VeiculoMapa> mapa() { return service.mapa(); }

    @GetMapping("/malha")
    public Malha malha() { return service.malha(); }

    @GetMapping("/historico/{veiculoId}")
    public List<PosicaoFrota> historico(@PathVariable int veiculoId) { return service.historico(veiculoId); }

    @PostMapping("/posicoes")
    @ResponseStatus(HttpStatus.CREATED)
    public PosicaoFrota registrar(@RequestBody Entrada entrada) { return service.registrar(entrada); }

    @PostMapping("/posicoes/{id}/cancelar")
    public PosicaoFrota cancelar(@PathVariable int id, @RequestBody Cancelamento c) {
        return service.cancelar(id, c);
    }
}
