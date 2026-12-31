package com.storebase.controller;

import com.storebase.model.Padaria.*;
import com.storebase.security.Acesso;
import com.storebase.service.PadariaService;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDate;
import java.util.List;

@Tag(name="Padaria e confeitaria — encomendas")
@RestController
@RequestMapping("/padaria/encomendas")
@PreAuthorize(Acesso.ENCOMENDAS_PADARIA+" and "+Acesso.ORCAMENTOS)
public class EncomendaPadariaController {
    private final PadariaService service;
    public EncomendaPadariaController(PadariaService service) { this.service=service; }
    @GetMapping public List<Encomenda> encomendas(@RequestParam LocalDate inicio,@RequestParam LocalDate fim) { return service.encomendas(inicio,fim); }
    @PostMapping @ResponseStatus(HttpStatus.CREATED) public Encomenda reservar(@RequestBody EntradaEncomenda e) { return service.reservar(e); }
    @PutMapping("/{id}") public Encomenda remarcar(@PathVariable int id,@RequestBody Remarcar e) { return service.remarcar(id,e); }
    @PutMapping("/{id}/status") public Encomenda mover(@PathVariable int id,@RequestBody AlterarEncomenda e) { return service.moverEncomenda(id,e); }
}
