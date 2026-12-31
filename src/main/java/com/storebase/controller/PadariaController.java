package com.storebase.controller;

import com.storebase.model.Padaria.*;
import com.storebase.model.Producao;
import com.storebase.security.Acesso;
import com.storebase.service.PadariaService;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDate;
import java.util.List;

@Tag(name="Padaria e confeitaria — fornadas")
@RestController
@RequestMapping("/padaria/fornadas")
@PreAuthorize(Acesso.PADARIA_PRODUCAO+" and "+Acesso.PRODUCAO)
public class PadariaController {
    private final PadariaService service;
    public PadariaController(PadariaService service) { this.service=service; }
    @GetMapping public List<Fornada> fornadas(@RequestParam LocalDate inicio,@RequestParam LocalDate fim) { return service.fornadas(inicio,fim); }
    @GetMapping("/validades") public List<Fornada> validades(@RequestParam LocalDate ate) { return service.validades(ate); }
    @GetMapping("/simulacao") public Producao.Simulacao simular(@RequestParam int receitaId,@RequestParam int lotes) { return service.simular(receitaId,lotes); }
    @PostMapping @ResponseStatus(HttpStatus.CREATED) public Fornada programar(@RequestBody EntradaFornada e) { return service.programar(e); }
    @PutMapping("/{id}/status") public Fornada mover(@PathVariable int id,@RequestBody AlterarFornada e) { return service.moverFornada(id,e); }
    @PostMapping("/{id}/produzir") public Fornada produzir(@PathVariable int id,@RequestBody Produzir e) { return service.produzir(id,e); }
    @PostMapping("/{id}/conferencia") public Fornada conferir(@PathVariable int id,@RequestBody ConferirValidade e) { return service.conferir(id,e); }
}
