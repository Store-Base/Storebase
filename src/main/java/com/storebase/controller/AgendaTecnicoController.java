package com.storebase.controller;

import com.storebase.model.AgendaTecnico;
import com.storebase.model.OrdemServico;
import com.storebase.security.Acesso;
import com.storebase.service.AgendaTecnicoService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
public class AgendaTecnicoController {

    @Autowired
    private AgendaTecnicoService service;

    @GetMapping("/agenda-tecnica")
    @PreAuthorize(Acesso.AGENDA_TECNICO)
    public AgendaTecnico.Periodo periodo(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate data,
                                         @RequestParam(defaultValue = "1") int dias) {
        return service.periodo(data, dias);
    }

    @GetMapping("/agenda-tecnica/tecnicos")
    @PreAuthorize(Acesso.AGENDAR_ORDEM)
    public List<AgendaTecnico.Pessoa> tecnicos() {
        return service.pessoas();
    }

    @GetMapping("/agenda-tecnica/ordens")
    @PreAuthorize(Acesso.AGENDA_TECNICO)
    public List<OrdemServico> ordens() {
        return service.ordensAbertas();
    }

    @GetMapping("/agenda-tecnica/ordem/{ordemId}")
    @PreAuthorize(Acesso.AGENDAR_ORDEM)
    public List<AgendaTecnico.Agendamento> daOrdem(@PathVariable int ordemId) {
        return service.daOrdem(ordemId);
    }

    @GetMapping("/agenda-tecnica/ordem/{ordemId}/endereco")
    @PreAuthorize(Acesso.AGENDAR_ORDEM)
    public AgendaTecnico.Endereco endereco(@PathVariable int ordemId) {
        return new AgendaTecnico.Endereco(service.enderecoDaOrdem(ordemId));
    }

    @PostMapping("/agenda-tecnica")
    @PreAuthorize(Acesso.AGENDAR_ORDEM)
    public ResponseEntity<AgendaTecnico.Salvo> agendar(@RequestBody AgendaTecnico.Entrada entrada,
                                                       Authentication usuario) {
        return ResponseEntity.status(201).body(service.agendar(entrada, Integer.parseInt(usuario.getName())));
    }

    @PutMapping("/agenda-tecnica/{id}")
    @PreAuthorize(Acesso.AGENDAR_ORDEM)
    public AgendaTecnico.Salvo atualizar(@PathVariable int id, @RequestBody AgendaTecnico.Entrada entrada,
                                         Authentication usuario) {
        return service.atualizar(id, entrada, Integer.parseInt(usuario.getName()));
    }

    @DeleteMapping("/agenda-tecnica/{id}")
    @PreAuthorize(Acesso.AGENDAR_ORDEM)
    public ResponseEntity<Void> excluir(@PathVariable int id, Authentication usuario) {
        service.excluir(id, Integer.parseInt(usuario.getName()));
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/agenda-tecnica/{id}/situacao")
    @PreAuthorize(Acesso.AGENDAR_ORDEM)
    public ResponseEntity<Void> situacao(@PathVariable int id, @RequestParam AgendaTecnico.Situacao situacao) {
        service.marcarSituacao(id, situacao);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/agenda-tecnica/{id}/ordem")
    @PreAuthorize(Acesso.ORDENS_SERVICO)
    public ResponseEntity<Map<String, Integer>> abrirOrdem(@PathVariable int id, Authentication usuario) {
        return ResponseEntity.status(201)
                .body(Map.of("id", service.abrirOrdem(id, Integer.parseInt(usuario.getName()))));
    }

    @PostMapping("/agenda-tecnica/{id}/cobrar")
    @PreAuthorize(Acesso.ORDENS_SERVICO)
    public ResponseEntity<Void> cobrar(@PathVariable int id, Authentication usuario) {
        service.cobrar(id, Integer.parseInt(usuario.getName()));
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/agenda-tecnica/limites/{tecnicoId}")
    @PreAuthorize(Acesso.AGENDA_TECNICO)
    public ResponseEntity<Void> limite(@PathVariable int tecnicoId, @RequestBody AgendaTecnico.Limite limite) {
        service.definirLimite(tecnicoId, limite.minutosDia());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/configuracoes/ordem-servico")
    @PreAuthorize(Acesso.AGENDAR_ORDEM + " or " + Acesso.CONFIGURACOES)
    public AgendaTecnico.Configuracao configuracao() {
        return service.configuracao();
    }

    @PutMapping("/configuracoes/ordem-servico")
    @PreAuthorize(Acesso.CONFIGURACOES)
    public ResponseEntity<Void> salvar(@RequestBody AgendaTecnico.Configuracao configuracao) {
        service.salvarConfiguracao(configuracao);
        return ResponseEntity.noContent().build();
    }
}
