package com.storebase.controller;

import com.storebase.model.Salao.*;
import com.storebase.security.Acesso;
import com.storebase.service.SalaoService;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDate;
import java.util.List;

@Tag(name="Salão, barbearia e estética")
@RestController
@RequestMapping("/salao")
@PreAuthorize(Acesso.ORDENS_SERVICO)
public class SalaoController {
    private final SalaoService service;
    public SalaoController(SalaoService service) { this.service=service; }
    @GetMapping("/opcoes") @PreAuthorize(Acesso.ORDENS_SERVICO+" and ("+Acesso.SALAO_AGENDA+" or "+Acesso.SALAO_HISTORICO+")")
    public Opcoes opcoes() { return service.opcoes(); }
    @GetMapping("/agenda") @PreAuthorize(Acesso.ORDENS_SERVICO+" and "+Acesso.SALAO_AGENDA)
    public Periodo agenda(@RequestParam LocalDate inicio,@RequestParam LocalDate fim) { return service.agenda(inicio,fim); }
    @PostMapping("/agenda") @PreAuthorize(Acesso.ORDENS_SERVICO+" and "+Acesso.SALAO_AGENDA) @ResponseStatus(HttpStatus.CREATED)
    public Registro agendar(@RequestBody Entrada e) { return service.agendar(e); }
    @PutMapping("/agenda/{id}") @PreAuthorize(Acesso.ORDENS_SERVICO+" and "+Acesso.SALAO_AGENDA)
    public Registro remarcar(@PathVariable int id,@RequestBody Remarcar e) { return service.remarcar(id,e); }
    @PutMapping("/agenda/{id}/status") @PreAuthorize(Acesso.ORDENS_SERVICO+" and "+Acesso.SALAO_AGENDA)
    public Registro mover(@PathVariable int id,@RequestBody Alterar e) { return service.mover(id,e); }
    @PostMapping("/bloqueios") @PreAuthorize(Acesso.ORDENS_SERVICO+" and "+Acesso.SALAO_AGENDA) @ResponseStatus(HttpStatus.CREATED)
    public Bloqueio bloquear(@RequestBody EntradaBloqueio e) { return service.bloquear(e); }
    @DeleteMapping("/bloqueios/{id}") @PreAuthorize(Acesso.ORDENS_SERVICO+" and "+Acesso.SALAO_AGENDA) @ResponseStatus(HttpStatus.NO_CONTENT)
    public void liberar(@PathVariable int id) { service.liberar(id); }
    @GetMapping("/historico") @PreAuthorize(Acesso.ORDENS_SERVICO+" and "+Acesso.SALAO_HISTORICO)
    public List<Registro> historico(@RequestParam LocalDate inicio,@RequestParam LocalDate fim,@RequestParam(required=false) Integer clienteId) { return service.historico(inicio,fim,clienteId); }
    @GetMapping("/retornos") @PreAuthorize(Acesso.ORDENS_SERVICO+" and "+Acesso.SALAO_HISTORICO)
    public List<Registro> retornos(@RequestParam LocalDate ate) { return service.retornos(ate); }
    @PutMapping("/historico/{id}/retorno") @PreAuthorize(Acesso.ORDENS_SERVICO+" and "+Acesso.SALAO_HISTORICO)
    public Registro retorno(@PathVariable int id,@RequestBody Retorno e) { return service.retorno(id,e); }
}
