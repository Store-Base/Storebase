package com.storebase.controller;

import org.springframework.web.bind.annotation.PutMapping;
import com.storebase.service.PlanoContaService;
import com.storebase.model.PlanoContas.Classificacao;
import com.storebase.model.Baixa;
import com.storebase.model.ContaReceber;
import com.storebase.security.Acesso;
import com.storebase.service.ContaReceberService;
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
@RequestMapping("/contas-receber")
@PreAuthorize(Acesso.CONTAS_RECEBER)
public class ContaReceberController {

    @Autowired
    private PlanoContaService planoService;

    @Autowired
    private ContaReceberService contaService;

    @GetMapping
    @PreAuthorize(Acesso.LER_CONTAS_RECEBER)
    public List<ContaReceber> listar() {
        return contaService.listar();
    }

    /** Debito lancado para o cliente, a vista ou parcelado. */
    @PostMapping
    @PreAuthorize(Acesso.DEBITO_CLIENTE)
    public ResponseEntity<Void> lancarDebito(@RequestBody ContaReceber.Debito debito, Authentication usuario) {
        contaService.lancarDebito(debito, Integer.parseInt(usuario.getName()));
        return ResponseEntity.status(201).build();
    }

    @PostMapping("/{id}/cancelar")
    @PreAuthorize(Acesso.CONTAS_RECEBER + " or " + Acesso.DEBITO_CLIENTE)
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
    @PreAuthorize(Acesso.CONTAS_RECEBER)
    public Classificacao classificacao(@PathVariable int id) {
        return planoService.buscarClassificacaoContaReceber(id);
    }

    @PutMapping("/{id}/classificacao")
    @PreAuthorize(Acesso.CONTAS_RECEBER)
    public ResponseEntity<Void> classificar(@PathVariable int id, @RequestBody Classificacao classificacao) {
        planoService.reclassificarContaReceber(id, classificacao);
        return ResponseEntity.noContent().build();
    }
}
