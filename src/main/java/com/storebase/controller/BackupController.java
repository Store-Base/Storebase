package com.storebase.controller;

import com.storebase.model.Backup;
import com.storebase.model.TesteRestauracao;
import com.storebase.security.Acesso;
import com.storebase.service.BackupService;
import com.storebase.service.TesteRestauracaoService;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

/** So o administrador: quem escolhe a pasta grava no computador do servidor, e o arquivo tem tudo. */
@RestController
@RequestMapping("/backup")
@PreAuthorize(Acesso.ADMINISTRADOR)
public class BackupController {

    @Autowired
    private BackupService service;

    @Autowired
    private TesteRestauracaoService testes;

    @GetMapping
    public Backup.Situacao situacao() {
        return service.situacao();
    }

    @PutMapping
    public Backup.Situacao salvar(@RequestBody Backup.Configuracao configuracao) {
        service.salvar(configuracao);
        return service.situacao();
    }

    public record Copia(String pasta, String senha, boolean removerSenha) {
    }

    @PutMapping("/copia")
    public Backup.Situacao salvarCopia(@RequestBody Copia copia) {
        service.salvarCopia(copia.pasta(), copia.senha(), copia.removerSenha());
        return service.situacao();
    }

    @Operation(summary = "Faz o backup na hora")
    @PostMapping("/executar")
    public Backup.Situacao executar(Authentication usuario) {
        return service.rodarAgora(Integer.parseInt(usuario.getName()));
    }

    @GetMapping("/teste")
    public TesteRestauracao.Situacao teste() {
        return testes.situacao();
    }

    public record Mensal(boolean mensal) {
    }

    @PutMapping("/teste")
    public TesteRestauracao.Situacao salvarTeste(@RequestBody Mensal dados) {
        testes.salvar(dados.mensal());
        return testes.situacao();
    }

    @Operation(summary = "Restaura o ultimo backup num banco a parte e compara")
    @PostMapping("/teste/executar")
    public TesteRestauracao.Situacao testar(Authentication usuario) {
        return testes.testar(false, Integer.parseInt(usuario.getName()));
    }
}
