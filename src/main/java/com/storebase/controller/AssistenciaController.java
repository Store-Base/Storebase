package com.storebase.controller;

import com.storebase.model.Assistencia.*;
import com.storebase.model.OrdemServico;
import com.storebase.security.Acesso;
import com.storebase.service.AssistenciaService;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDate;
import java.util.List;

@Tag(name="Assistência técnica")
@RestController
@RequestMapping("/assistencia")
@PreAuthorize(Acesso.ASSISTENCIA+" and "+Acesso.ORDENS_SERVICO)
public class AssistenciaController {
    private final AssistenciaService service;
    public AssistenciaController(AssistenciaService service) { this.service=service; }
    @GetMapping
    public Painel painel(@RequestParam LocalDate inicio,@RequestParam LocalDate fim) { return service.painel(inicio,fim); }
    @GetMapping("/equipamentos")
    public List<Equipamento> equipamentos() { return service.equipamentos(); }
    @GetMapping("/equipamentos/{id}/garantias")
    public List<Garantia> garantias(@PathVariable int id) { return service.garantias(id); }
    @GetMapping("/equipamentos/{id}/historico")
    public List<Atendimento> historico(@PathVariable int id) { return service.historico(id); }
    @GetMapping("/tecnicos")
    public List<OrdemServico.Tecnico> tecnicos() { return service.tecnicos(); }
    @PostMapping("/atendimentos")
    @ResponseStatus(HttpStatus.CREATED)
    public Atendimento receber(@RequestBody Entrada entrada) { return service.receber(entrada); }
    @GetMapping("/atendimentos/{ordem}")
    public Atendimento detalhe(@PathVariable int ordem) { return service.detalhe(ordem); }
    @GetMapping("/atendimentos/{ordem}/testes")
    public List<Teste> testes(@PathVariable int ordem) { return service.testes(ordem); }
    @PostMapping("/atendimentos/{ordem}/testes")
    @ResponseStatus(HttpStatus.CREATED)
    public Atendimento testar(@PathVariable int ordem,@RequestBody EntradaTeste entrada) { return service.testar(ordem,entrada); }
}
