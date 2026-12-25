package com.storebase.controller;

import com.storebase.model.Ncm;
import com.storebase.security.Acesso;
import com.storebase.service.NcmService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/ncm")
public class NcmController {

    @Autowired
    private NcmService service;

    @GetMapping
    @PreAuthorize(Acesso.LER_CODIGOS_FISCAIS)
    public List<Ncm> buscar(@RequestParam(required = false) String busca) {
        return service.buscar(busca);
    }

    @GetMapping("/situacao")
    @PreAuthorize(Acesso.LER_CODIGOS_FISCAIS + " or " + Acesso.CONFIGURACOES)
    public Ncm.Situacao situacao() {
        return service.situacao();
    }

    @GetMapping("/problemas")
    @PreAuthorize(Acesso.PRODUTOS)
    public List<Ncm.Problema> problemas() {
        return service.problemas();
    }

    @PostMapping("/atualizar")
    @PreAuthorize(Acesso.PRODUTOS + " or " + Acesso.CONFIGURACOES)
    public Ncm.Situacao atualizar() {
        return service.atualizar();
    }
}
