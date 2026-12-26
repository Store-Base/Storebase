package com.storebase.controller;

import com.storebase.model.Analise.CalendarioFinanceiro;
import com.storebase.security.Acesso;
import com.storebase.service.CalendarioFinanceiroService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/calendario-financeiro")
@PreAuthorize(Acesso.CALENDARIO_FINANCEIRO)
public class CalendarioFinanceiroController {

    @Autowired
    private CalendarioFinanceiroService service;

    @GetMapping
    public CalendarioFinanceiro montar(@RequestParam(required = false) String mes) {
        return service.montar(mes);
    }
}
