package com.storebase.controller;

import com.storebase.model.Pagina;
import com.storebase.model.RegistroAuditoria;
import com.storebase.security.Acesso;
import com.storebase.service.AuditoriaService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@RequestMapping("/auditoria")
@PreAuthorize(Acesso.AUDITORIA)
public class AuditoriaController {

    @Autowired
    private AuditoriaService auditoriaService;

    @GetMapping
    public Pagina<RegistroAuditoria> listar(
            @RequestParam(required = false) RegistroAuditoria.Entidade entidade,
            @RequestParam(required = false) Integer funcionarioId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataInicio,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataFim,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return auditoriaService.listar(
                new RegistroAuditoria.Filtro(entidade, funcionarioId, dataInicio, dataFim, search), page, size);
    }
}
