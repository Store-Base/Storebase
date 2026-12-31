package com.storebase.controller;

import com.storebase.model.Oficina.*;
import com.storebase.model.OrdemServico;
import com.storebase.security.Acesso;
import com.storebase.service.OficinaService;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDate;
import java.util.List;

@Tag(name = "Oficina mecânica")
@RestController
@RequestMapping("/oficina")
@PreAuthorize(Acesso.OFICINA + " and " + Acesso.ORDENS_SERVICO)
public class OficinaController {
    private final OficinaService service;
    public OficinaController(OficinaService service) { this.service = service; }
    @GetMapping("/veiculos")
    public List<Veiculo> veiculos() { return service.veiculos(); }
    @PostMapping("/veiculos")
    @ResponseStatus(HttpStatus.CREATED)
    public Veiculo cadastrar(@RequestBody EntradaVeiculo entrada) { return service.cadastrar(entrada); }
    @PutMapping("/veiculos/{id}")
    public Veiculo atualizar(@PathVariable int id, @RequestBody EntradaVeiculo entrada) { return service.atualizar(id, entrada); }
    @GetMapping("/veiculos/{id}/historico")
    public List<Atendimento> historico(@PathVariable int id) { return service.historico(id); }
    @GetMapping("/clientes")
    public List<ClienteOpcao> clientes() { return service.clientes(); }
    @GetMapping("/tecnicos")
    public List<OrdemServico.Tecnico> tecnicos() { return service.tecnicos(); }
    @GetMapping
    public Painel painel(@RequestParam LocalDate inicio, @RequestParam LocalDate fim) { return service.painel(inicio, fim); }
    @PostMapping("/atendimentos")
    @ResponseStatus(HttpStatus.CREATED)
    public Atendimento receber(@RequestBody EntradaAtendimento entrada) { return service.receber(entrada); }
    @GetMapping("/atendimentos/{ordem}")
    public Atendimento detalhe(@PathVariable int ordem) { return service.detalhe(ordem); }
}
