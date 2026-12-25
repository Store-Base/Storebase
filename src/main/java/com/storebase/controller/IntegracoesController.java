package com.storebase.controller;

import com.storebase.model.Integracoes.Calendario;
import com.storebase.model.Integracoes.Chaves;
import com.storebase.model.Integracoes.Empresa;
import com.storebase.model.Integracoes.Feriado;
import com.storebase.model.Integracoes.Vencimentos;
import com.storebase.security.Acesso;
import com.storebase.service.CnpjService;
import com.storebase.service.FeriadoService;
import com.storebase.service.IntegracoesService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** As chaves valem para o sistema todo; os feriados locais e a regra de vencimento, para a empresa atual. */
@RestController
public class IntegracoesController {

    @Autowired
    private IntegracoesService integracoes;

    @Autowired
    private CnpjService cnpjService;

    @Autowired
    private FeriadoService feriadoService;

    /** Todos leem: e o que diz a cada tela o que mostrar. */
    @GetMapping("/integracoes")
    @PreAuthorize(Acesso.TODOS)
    public Chaves chaves() {
        return integracoes.chaves();
    }

    @PutMapping("/integracoes")
    @PreAuthorize(Acesso.ADMINISTRADOR)
    public Chaves salvar(@RequestBody Chaves chaves) {
        integracoes.salvar(chaves);
        return integracoes.chaves();
    }

    @GetMapping("/consultas/cnpj/{cnpj}")
    @PreAuthorize(Acesso.CONSULTAR_CNPJ)
    public Empresa cnpj(@PathVariable String cnpj) {
        return cnpjService.consultar(cnpj);
    }

    @GetMapping("/feriados")
    @PreAuthorize(Acesso.CONFIGURACOES)
    public Calendario calendario() {
        return feriadoService.calendario();
    }

    @PostMapping("/feriados/atualizar")
    @PreAuthorize(Acesso.CONFIGURACOES)
    public Calendario atualizar() {
        return feriadoService.atualizar();
    }

    @PutMapping("/feriados/configuracao")
    @PreAuthorize(Acesso.CONFIGURACOES)
    public Calendario configurar(@RequestBody Vencimentos vencimentos) {
        feriadoService.salvarConfiguracao(vencimentos);
        return feriadoService.calendario();
    }

    @PostMapping("/feriados/locais")
    @PreAuthorize(Acesso.CONFIGURACOES)
    public Calendario cadastrar(@RequestBody Feriado feriado) {
        feriadoService.cadastrar(feriado);
        return feriadoService.calendario();
    }

    @DeleteMapping("/feriados/locais/{id}")
    @PreAuthorize(Acesso.CONFIGURACOES)
    public Calendario excluir(@PathVariable int id) {
        feriadoService.excluir(id);
        return feriadoService.calendario();
    }
}
