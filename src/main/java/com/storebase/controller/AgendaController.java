package com.storebase.controller;

import com.storebase.model.Agenda.Configuracao;
import com.storebase.model.Agenda.Mes;
import com.storebase.model.Agenda.Opcao;
import com.storebase.model.Agenda.Tarefa;
import com.storebase.model.Agenda.Vinculo;
import com.storebase.security.Acesso;
import com.storebase.service.AgendaService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.YearMonth;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/agenda")
@PreAuthorize(Acesso.AGENDA)
public class AgendaController {

    @Autowired
    private AgendaService agendaService;

    @GetMapping
    public Mes mes(@RequestParam YearMonth mes, @RequestParam(required = false) Integer pessoa) {
        return agendaService.mes(mes, pessoa);
    }

    @GetMapping("/lembretes")
    public List<Tarefa> lembretes() {
        return agendaService.lembretes();
    }

    @GetMapping("/responsaveis")
    public List<Opcao> responsaveis() {
        return agendaService.responsaveis();
    }

    @GetMapping("/vinculos")
    public List<Opcao> vinculos(@RequestParam Vinculo tipo, @RequestParam(required = false) String busca) {
        return agendaService.vinculos(tipo, busca);
    }

    @PostMapping
    public ResponseEntity<Map<String, Integer>> cadastrar(@RequestBody Tarefa tarefa) {
        return ResponseEntity.status(201).body(Map.of("id", agendaService.cadastrar(tarefa)));
    }

    @PutMapping("/{id}")
    public ResponseEntity<Void> atualizar(@PathVariable int id, @RequestBody Tarefa tarefa) {
        agendaService.atualizar(id, tarefa);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/{id}/conclusao")
    public ResponseEntity<Void> concluir(@PathVariable int id, @RequestBody Map<String, Boolean> corpo) {
        agendaService.concluir(id, Boolean.TRUE.equals(corpo.get("concluida")));
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> excluir(@PathVariable int id) {
        agendaService.excluir(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/configuracao")
    @PreAuthorize(Acesso.AGENDA + " or " + Acesso.CONFIGURACOES)
    public Configuracao configuracao() {
        return agendaService.configuracao();
    }

    @PutMapping("/configuracao")
    @PreAuthorize(Acesso.CONFIGURACOES)
    public Configuracao salvar(@RequestBody Configuracao configuracao) {
        agendaService.salvarConfiguracao(configuracao);
        return agendaService.configuracao();
    }
}
