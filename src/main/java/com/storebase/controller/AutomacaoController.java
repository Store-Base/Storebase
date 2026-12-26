package com.storebase.controller;

import com.storebase.model.Agenda.Opcao;
import com.storebase.model.Agendados.Painel;
import com.storebase.model.Agendados.Relatorio;
import com.storebase.model.Automacao.Regra;
import com.storebase.model.Automacao.Repetida;
import com.storebase.security.Acesso;
import com.storebase.service.AgendadosService;
import com.storebase.service.AutomacaoService;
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

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/automacoes")
@PreAuthorize(Acesso.AUTOMACOES)
public class AutomacaoController {

    @Autowired
    private AutomacaoService automacoes;

    @Autowired
    private AgendadosService agendados;

    @GetMapping
    public com.storebase.model.Automacao.Painel painel() {
        return automacoes.tela();
    }

    @PostMapping
    public ResponseEntity<Map<String, Integer>> cadastrar(@RequestBody Regra regra) {
        return criado(automacoes.cadastrar(regra));
    }

    @PutMapping("/{id}")
    public void atualizar(@PathVariable int id, @RequestBody Regra regra) {
        automacoes.atualizar(id, regra);
    }

    @PutMapping("/{id}/ligada")
    public void ligar(@PathVariable int id, @RequestParam boolean ligada) {
        automacoes.ligar(id, ligada);
    }

    @DeleteMapping("/{id}")
    public void excluir(@PathVariable int id) {
        automacoes.excluir(id);
    }

    @PostMapping("/testar")
    public List<String> testar(@RequestBody Regra regra) {
        return automacoes.testar(regra);
    }

    // --- tarefas repetidas ---

    @GetMapping("/repetidas")
    public List<Repetida> repetidas() {
        return automacoes.repetidas();
    }

    @GetMapping("/repetidas/responsaveis")
    public List<Opcao> responsaveis() {
        return automacoes.responsaveis();
    }

    @PostMapping("/repetidas")
    public ResponseEntity<Map<String, Integer>> cadastrarRepetida(@RequestBody Repetida tarefa) {
        return criado(automacoes.cadastrarRepetida(tarefa));
    }

    @PutMapping("/repetidas/{id}")
    public void atualizarRepetida(@PathVariable int id, @RequestBody Repetida tarefa) {
        automacoes.atualizarRepetida(id, tarefa);
    }

    @DeleteMapping("/repetidas/{id}")
    public void excluirRepetida(@PathVariable int id) {
        automacoes.excluirRepetida(id);
    }

    // --- relatorios agendados ---

    @GetMapping("/relatorios")
    public Painel relatorios() {
        return agendados.painel();
    }

    /** Quem grava no disco e o servidor: escolher a pasta e so do administrador. */
    @PostMapping("/relatorios")
    @PreAuthorize(Acesso.ADMINISTRADOR)
    public ResponseEntity<Map<String, Integer>> cadastrarRelatorio(@RequestBody Relatorio relatorio) {
        return criado(agendados.cadastrar(relatorio));
    }

    @PutMapping("/relatorios/{id}")
    @PreAuthorize(Acesso.ADMINISTRADOR)
    public void atualizarRelatorio(@PathVariable int id, @RequestBody Relatorio relatorio) {
        agendados.atualizar(id, relatorio);
    }

    @DeleteMapping("/relatorios/{id}")
    @PreAuthorize(Acesso.ADMINISTRADOR)
    public void excluirRelatorio(@PathVariable int id) {
        agendados.excluir(id);
    }

    @PostMapping("/relatorios/{id}/gerar")
    public Map<String, String> gerar(@PathVariable int id) {
        return Map.of("arquivo", agendados.gerarAgora(id));
    }

    private static ResponseEntity<Map<String, Integer>> criado(int id) {
        return ResponseEntity.status(201).body(Map.of("id", id));
    }
}
