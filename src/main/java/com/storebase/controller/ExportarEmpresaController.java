package com.storebase.controller;

import com.storebase.security.Acesso;
import com.storebase.service.ExportarEmpresaService;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ExportarEmpresaController {

    @Autowired
    private ExportarEmpresaService service;

    public record Confirmacao(String senha) {
    }

    @Operation(summary = "Todos os dados da empresa atual", description = "Pede a senha e fica na Auditoria.")
    @PostMapping("/exportacoes/empresa")
    @PreAuthorize(Acesso.EXPORTAR_DADOS)
    public ExportarEmpresaService.Exportado exportar(@RequestBody Confirmacao confirmacao, Authentication usuario) {
        return service.exportar(confirmacao.senha(), Integer.parseInt(usuario.getName()));
    }
}
