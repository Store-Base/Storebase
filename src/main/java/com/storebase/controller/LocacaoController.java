package com.storebase.controller;

import com.storebase.model.Locacao;
import com.storebase.model.Locacao.*;
import com.storebase.security.Acesso;
import com.storebase.service.LocacaoService;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@Tag(name = "Aluguéis")
@RestController
@RequestMapping("/alugueis")
@PreAuthorize(Acesso.ALUGUEIS)
public class LocacaoController {
    private final LocacaoService service;
    public LocacaoController(LocacaoService service) { this.service = service; }
    @GetMapping("/itens")
    public List<Item> itens() { return service.itens(); }
    @PostMapping("/itens")
    @ResponseStatus(HttpStatus.CREATED)
    public Item cadastrarItem(@RequestBody EntradaItem entrada) { return service.cadastrarItem(entrada); }
    @PutMapping("/itens/{id}")
    public Item atualizarItem(@PathVariable int id, @RequestBody EntradaItem entrada) { return service.atualizarItem(id, entrada); }
    @GetMapping("/clientes")
    public List<ClienteOpcao> clientes() { return service.clientes(); }
    @GetMapping("/disponibilidade")
    public List<Disponibilidade> disponibilidade(@RequestParam LocalDate inicio, @RequestParam LocalDate fim) {
        return service.disponibilidade(inicio, fim);
    }
    @GetMapping
    public Painel painel(@RequestParam LocalDate inicio, @RequestParam LocalDate fim) { return service.painel(inicio, fim); }
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Locacao cadastrar(@RequestBody Entrada entrada) { return service.cadastrar(entrada); }
    @GetMapping("/{id}/historico")
    public List<Evento> historico(@PathVariable int id) { return service.historico(id); }
    @PostMapping("/{id}/andamento")
    public Locacao andamento(@PathVariable int id, @RequestBody Andamento entrada) { return service.andamento(id, entrada); }
}
