package com.storebase.controller;

import com.storebase.model.AcessoTemporario;
import com.storebase.security.Acesso;
import com.storebase.service.AcessoTemporarioService;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** So o administrador empresta telas, como so ele muda as telas de um funcionario. */
@RestController
@RequestMapping("/acessos-temporarios")
@PreAuthorize(Acesso.ADMINISTRADOR)
public class AcessoTemporarioController {

    @Autowired
    private AcessoTemporarioService service;

    @GetMapping
    public List<AcessoTemporario> listar() {
        return service.listar();
    }

    @PostMapping
    public List<AcessoTemporario> liberar(@RequestBody AcessoTemporario.Pedido pedido, Authentication usuario) {
        service.liberar(pedido, Integer.parseInt(usuario.getName()));
        return service.listar();
    }

    @PostMapping("/{id}/encerrar")
    public List<AcessoTemporario> encerrar(@PathVariable int id, Authentication usuario) {
        service.encerrar(id, Integer.parseInt(usuario.getName()));
        return service.listar();
    }

    @Operation(summary = "As telas emprestadas a quem está chamando, com os segundos que faltam")
    @GetMapping("/meus")
    @PreAuthorize(Acesso.TODOS)
    public List<AcessoTemporario.Meu> meus(Authentication usuario) {
        return service.valendo(Integer.parseInt(usuario.getName()));
    }
}
