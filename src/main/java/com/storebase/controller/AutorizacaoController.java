package com.storebase.controller;

import com.storebase.model.Autorizacao;
import com.storebase.security.Acesso;
import com.storebase.service.AutorizacaoService;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/autorizacoes")
public class AutorizacaoController {

    @Autowired
    private AutorizacaoService autorizacaoService;

    @GetMapping("/configuracao")
    @PreAuthorize(Acesso.TODOS)
    public Autorizacao.Configuracao buscarConfiguracao() {
        return autorizacaoService.buscarConfiguracao();
    }

    /** So o administrador: quem escolhesse os autorizadores poderia incluir a si mesmo. */
    @PutMapping("/configuracao")
    @PreAuthorize(Acesso.ADMINISTRADOR)
    public Autorizacao.Configuracao salvarConfiguracao(@RequestBody Autorizacao.Configuracao configuracao) {
        autorizacaoService.salvarConfiguracao(configuracao);
        return autorizacaoService.buscarConfiguracao();
    }

    @Operation(summary = "Confere a senha do gerente e devolve uma autorizacao de um uso so")
    @PostMapping
    @PreAuthorize(Acesso.VENDER + " or " + Acesso.PERDAS)
    public Autorizacao.Dada autorizar(@RequestBody Autorizacao.Pedido pedido, Authentication usuario) {
        return autorizacaoService.autorizar(pedido, Integer.parseInt(usuario.getName()));
    }
}
