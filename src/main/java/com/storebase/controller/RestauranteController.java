package com.storebase.controller;

import com.storebase.model.FormaPagamento;
import com.storebase.model.Restaurante.*;
import com.storebase.security.Acesso;
import com.storebase.service.RestauranteService;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDate;
import java.util.List;

@Tag(name="Restaurante e lanchonete")
@RestController
@RequestMapping("/restaurante")
@PreAuthorize(Acesso.RESTAURANTE)
public class RestauranteController {
    private final RestauranteService service;
    public RestauranteController(RestauranteService service) { this.service=service; }
    @GetMapping("/mesas") public List<Mesa> mesas() { return service.mesas(); }
    @PostMapping("/mesas") @ResponseStatus(HttpStatus.CREATED)
    public Mesa criarMesa(@RequestBody EntradaMesa e) { return service.salvarMesa(null,e); }
    @PutMapping("/mesas/{id}") public Mesa editarMesa(@PathVariable int id,@RequestBody EntradaMesa e) { return service.salvarMesa(id,e); }
    @GetMapping("/produtos") public List<ProdutoDisponivel> produtos() { return service.produtos(); }
    @GetMapping("/cardapio") public List<Cardapio> cardapio() { return service.cardapio(); }
    @PutMapping("/cardapio/{id}") public Cardapio cardapio(@PathVariable int id,@RequestBody EntradaCardapio e) { return service.salvarCardapio(id,e); }
    @GetMapping("/comandas") public List<Comanda> comandas(@RequestParam LocalDate inicio,@RequestParam LocalDate fim) { return service.comandas(inicio,fim); }
    @GetMapping("/comandas/{id}") public Detalhe detalhe(@PathVariable int id) { return service.detalhe(id); }
    @PostMapping("/comandas") @ResponseStatus(HttpStatus.CREATED)
    public Detalhe abrir(@RequestBody Abertura e) { return service.abrir(e); }
    @PostMapping("/comandas/{id}/itens") @ResponseStatus(HttpStatus.CREATED)
    public Detalhe adicionar(@PathVariable int id,@RequestBody EntradaItem e) { return service.adicionar(id,e); }
    @PutMapping("/itens/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void mudar(@PathVariable int id,@RequestBody Mudanca e) { service.mudarItem(id,e); }
    @PostMapping("/comandas/{id}/cancelar") public Detalhe cancelar(@PathVariable int id,@RequestBody Cancelamento e) { return service.cancelar(id,e); }
    @GetMapping("/pagamentos") @PreAuthorize(Acesso.RESTAURANTE+" and "+Acesso.VENDER)
    public List<FormaPagamento> pagamentos() { return service.pagamentos(); }
    @GetMapping("/comandas/{id}/conferencia") @PreAuthorize(Acesso.RESTAURANTE+" and "+Acesso.VENDER)
    public Conferencia conferir(@PathVariable int id) { return service.conferir(id); }
    @PostMapping("/comandas/{id}/fechar") @PreAuthorize(Acesso.RESTAURANTE+" and "+Acesso.VENDER)
    public Detalhe fechar(@PathVariable int id,@RequestBody Fechamento e) { return service.fechar(id,e); }
}
