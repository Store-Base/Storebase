package com.storebase.controller;

import com.storebase.security.Acesso;
import com.storebase.service.PlanilhaService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/** Envio das vendas e do estoque para o Google Planilhas. */
@RestController
@RequestMapping("/planilha-google")
@PreAuthorize(Acesso.PLANILHAS)
public class PlanilhaController {

    @Autowired
    private PlanilhaService service;

    @GetMapping
    public PlanilhaService.Situacao situacao() {
        return service.situacao();
    }

    public record Credenciais(String clientId, String segredo) {
    }

    @PutMapping("/credenciais")
    @PreAuthorize(Acesso.ADMINISTRADOR)
    public PlanilhaService.Situacao credenciais(@RequestBody Credenciais dados) {
        service.credenciais(dados.clientId(), dados.segredo());
        return service.situacao();
    }

    @PutMapping
    public PlanilhaService.Situacao salvar(@RequestBody PlanilhaService.Opcoes opcoes) {
        service.salvar(opcoes);
        return service.situacao();
    }

    public record Retorno(String endereco) {
    }

    @PostMapping("/autorizar")
    public Map<String, String> autorizar(@RequestBody Retorno retorno) {
        return Map.of("url", service.autorizar(retorno.endereco()));
    }

    public record Codigo(String codigo, String estado) {
    }

    @PostMapping("/retorno")
    public PlanilhaService.Situacao retorno(@RequestBody Codigo dados) {
        service.concluirEntrada(dados.codigo(), dados.estado());
        return service.situacao();
    }

    @DeleteMapping("/conta")
    public PlanilhaService.Situacao desligar() {
        service.desligar();
        return service.situacao();
    }

    @PostMapping("/enviar")
    public PlanilhaService.Situacao enviar() {
        return service.enviarAgora();
    }
}
