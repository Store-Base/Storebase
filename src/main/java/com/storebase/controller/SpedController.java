package com.storebase.controller;

import com.storebase.model.Sped;
import com.storebase.security.Acesso;
import com.storebase.service.SpedService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@RequestMapping("/sped")
@PreAuthorize(Acesso.SPED)
public class SpedController {

    @Autowired
    private SpedService spedService;

    /** @param mes qualquer dia do mes */
    @GetMapping
    public Sped.Arquivo gerar(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate mes) {
        return spedService.gerar(mes);
    }
}
