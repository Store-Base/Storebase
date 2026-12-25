package com.storebase.controller;

import com.storebase.model.Fechamento;
import com.storebase.security.Acesso;
import com.storebase.service.FechamentoService;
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

@RestController
@RequestMapping("/fechamentos")
@PreAuthorize(Acesso.FECHAMENTO)
public class FechamentoController {

    public record Reabertura(String senha, String motivo) {
    }

    @Autowired
    private FechamentoService service;

    @GetMapping
    public List<Fechamento.Mes> listar() {
        return service.listar();
    }

    @GetMapping("/{mes}")
    public Fechamento.Detalhe detalhar(@PathVariable String mes) {
        return service.detalhar(mes);
    }

    @PostMapping("/{mes}/fechar")
    public void fechar(@PathVariable String mes, Authentication usuario) {
        service.fechar(mes, Integer.parseInt(usuario.getName()));
    }

    /** So o administrador reabre, mesmo que outra pessoa tenha a tela e possa fechar. */
    @PreAuthorize(Acesso.ADMINISTRADOR)
    @PostMapping("/{mes}/reabrir")
    public void reabrir(@PathVariable String mes, @RequestBody Reabertura pedido, Authentication usuario) {
        service.reabrir(mes, pedido.senha(), pedido.motivo(), Integer.parseInt(usuario.getName()));
    }
}
