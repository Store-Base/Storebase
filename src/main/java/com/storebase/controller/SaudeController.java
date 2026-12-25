package com.storebase.controller;

import com.storebase.security.Acesso;
import com.storebase.service.SaudeService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/saude")
@PreAuthorize(Acesso.SAUDE)
public class SaudeController {

    @Autowired
    private SaudeService service;

    @GetMapping
    public SaudeService.Situacao situacao() {
        return service.situacao();
    }
}
