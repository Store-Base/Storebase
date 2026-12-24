package com.storebase.controller;

import org.springframework.web.bind.annotation.PutMapping;
import com.storebase.service.PlanoContaService;
import com.storebase.model.PlanoContas.Classificacao;
import com.storebase.model.Baixa;
import com.storebase.model.ContaPagar;
import com.storebase.security.Acesso;
import com.storebase.service.ContaPagarService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/contas-pagar")
@PreAuthorize(Acesso.CONTAS_PAGAR)
public class ContaPagarController {

    @Autowired
    private PlanoContaService planoService;

    @Autowired
    private ContaPagarService contaService;

    @GetMapping
    public List<ContaPagar> listar() {
        return contaService.listar();
    }

    @PostMapping
    public ResponseEntity<Void> cadastrar(@RequestBody ContaPagar.Nova conta, Authentication usuario) {
        contaService.cadastrar(conta, Integer.parseInt(usuario.getName()));
        return ResponseEntity.status(201).build();
    }

    @PostMapping("/{id}/cancelar")
    public ResponseEntity<Void> cancelar(@PathVariable int id) {
        contaService.cancelar(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}/baixas")
    public List<Baixa> listarBaixas(@PathVariable int id) {
        return contaService.listarBaixas(id);
    }

    @PostMapping("/baixas")
    public ResponseEntity<Void> baixar(@RequestBody Baixa.Pedido pedido, Authentication usuario) {
        contaService.baixar(pedido, Integer.parseInt(usuario.getName()));
        return ResponseEntity.status(201).build();
    }

    @PostMapping("/baixas/{id}/estornar")
    public ResponseEntity<Void> estornar(@PathVariable long id, Authentication usuario) {
        contaService.estornar(id, Integer.parseInt(usuario.getName()));
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}/classificacao")
    @PreAuthorize(Acesso.CONTAS_PAGAR)
    public Classificacao classificacao(@PathVariable int id) {
        return planoService.buscarClassificacaoContaPagar(id);
    }

    @PutMapping("/{id}/classificacao")
    @PreAuthorize(Acesso.CONTAS_PAGAR)
    public ResponseEntity<Void> classificar(@PathVariable int id, @RequestBody Classificacao classificacao) {
        planoService.reclassificarContaPagar(id, classificacao);
        return ResponseEntity.noContent().build();
    }
}
