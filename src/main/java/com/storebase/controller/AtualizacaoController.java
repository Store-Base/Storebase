package com.storebase.controller;

import com.storebase.security.Acesso;
import com.storebase.service.AtualizacaoService;
import com.storebase.service.FuncionarioService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** So o administrador: troca o programa e o banco de todo mundo. */
@RestController
@RequestMapping("/atualizacao")
@PreAuthorize(Acesso.ADMINISTRADOR)
public class AtualizacaoController {

    public record Confirmacao(String senha) {
    }

    @Autowired
    private AtualizacaoService service;

    @Autowired
    private FuncionarioService funcionarioService;

    @GetMapping
    public AtualizacaoService.Situacao situacao(@RequestParam(defaultValue = "false") boolean procurar) {
        return service.situacao(procurar);
    }

    @PostMapping
    public void atualizar(@RequestBody Confirmacao pedido, Authentication usuario) {
        funcionarioService.conferirSenha(Integer.parseInt(usuario.getName()), pedido.senha());
        service.atualizar();
    }
}
