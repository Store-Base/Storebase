package com.storebase.controller;

import com.storebase.model.PerfilCompra.Perfil;
import com.storebase.model.Relacionamento;
import com.storebase.security.Acesso;
import com.storebase.service.RelacionamentoService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/** Aniversarios, sumidos, perfil de compra, grupos e preferencias. */
@RestController
public class RelacionamentoController {

    @Autowired
    private RelacionamentoService service;

    @GetMapping("/relacionamento/aniversariantes")
    @PreAuthorize(Acesso.RELACIONAMENTO)
    public List<Relacionamento.Aniversariante> aniversariantes(@RequestParam(defaultValue = "30") int dias) {
        return service.aniversariantes(dias);
    }

    @GetMapping("/relacionamento/sumidos")
    @PreAuthorize(Acesso.RELACIONAMENTO)
    public List<Relacionamento.Cliente> sumidos() {
        return service.sumidos();
    }

    @GetMapping("/relacionamento/perfis")
    @PreAuthorize(Acesso.RELACIONAMENTO)
    public List<Relacionamento.Cliente> perfis() {
        return service.clientes();
    }

    @GetMapping("/relacionamento/configuracao")
    @PreAuthorize(Acesso.RELACIONAMENTO)
    public Relacionamento.Configuracao configuracao() {
        return service.configuracao();
    }

    @PutMapping("/relacionamento/configuracao")
    @PreAuthorize(Acesso.RELACIONAMENTO)
    public ResponseEntity<Void> salvarConfiguracao(@RequestBody Relacionamento.Configuracao configuracao) {
        service.salvarConfiguracao(configuracao);
        return ResponseEntity.noContent().build();
    }

    /** A etiqueta de cada cliente que ja comprou, para as listas. */
    @GetMapping("/relacionamento/etiquetas")
    @PreAuthorize(Acesso.LER_CLIENTES)
    public Map<Integer, Perfil> etiquetas() {
        return service.etiquetas();
    }

    @GetMapping("/relacionamento/clientes/{id}")
    @PreAuthorize(Acesso.LER_CLIENTES)
    public Relacionamento.Resumo resumo(@PathVariable int id) {
        return service.resumo(id);
    }

    public record DadosGrupo(String nome, BigDecimal limiteFiado) {
    }

    @GetMapping("/grupos-clientes")
    @PreAuthorize(Acesso.GRUPOS_CLIENTES)
    public List<Relacionamento.Grupo> grupos() {
        return service.grupos();
    }

    @PostMapping("/grupos-clientes")
    @PreAuthorize(Acesso.GRUPOS_CLIENTES)
    public ResponseEntity<Map<String, Integer>> criarGrupo(@RequestBody DadosGrupo dados) {
        return ResponseEntity.status(201)
                .body(Map.of("id", service.salvarGrupo(null, dados.nome(), dados.limiteFiado())));
    }

    @PutMapping("/grupos-clientes/{id}")
    @PreAuthorize(Acesso.GRUPOS_CLIENTES)
    public ResponseEntity<Void> mudarGrupo(@PathVariable int id, @RequestBody DadosGrupo dados) {
        service.salvarGrupo(id, dados.nome(), dados.limiteFiado());
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/grupos-clientes/{id}")
    @PreAuthorize(Acesso.GRUPOS_CLIENTES)
    public ResponseEntity<Void> excluirGrupo(@PathVariable int id) {
        service.excluirGrupo(id);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/grupos-clientes/{id}/clientes/{clienteId}")
    @PreAuthorize(Acesso.GRUPOS_CLIENTES)
    public ResponseEntity<Void> incluir(@PathVariable int id, @PathVariable int clienteId) {
        service.incluir(id, clienteId);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/grupos-clientes/{id}/clientes/{clienteId}")
    @PreAuthorize(Acesso.GRUPOS_CLIENTES)
    public ResponseEntity<Void> retirar(@PathVariable int id, @PathVariable int clienteId) {
        service.retirar(id, clienteId);
        return ResponseEntity.noContent().build();
    }

    public record DadosCampo(String nome, Boolean ativo) {
    }

    @GetMapping("/preferencias/campos")
    @PreAuthorize(Acesso.LER_CLIENTES + " or " + Acesso.CONFIGURACOES)
    public List<Relacionamento.Campo> campos() {
        return service.campos();
    }

    @PostMapping("/preferencias/campos")
    @PreAuthorize(Acesso.CONFIGURACOES)
    public ResponseEntity<Void> criarCampo(@RequestBody DadosCampo dados) {
        service.salvarCampo(null, dados.nome(), true);
        return ResponseEntity.status(201).build();
    }

    @PutMapping("/preferencias/campos/{id}")
    @PreAuthorize(Acesso.CONFIGURACOES)
    public ResponseEntity<Void> mudarCampo(@PathVariable int id, @RequestBody DadosCampo dados) {
        service.salvarCampo(id, dados.nome(), !Boolean.FALSE.equals(dados.ativo()));
        return ResponseEntity.noContent().build();
    }
}
