package com.storebase.controller;

import com.storebase.security.Acesso;
import com.storebase.service.TelegramService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/** So o administrador: o resumo junta os numeros de todas as empresas. */
@RestController
@RequestMapping("/telegram")
@PreAuthorize(Acesso.ADMINISTRADOR)
public class TelegramController {

    @Autowired
    private TelegramService service;

    @GetMapping
    public TelegramService.Situacao situacao() {
        return service.situacao();
    }

    @PutMapping
    public TelegramService.Situacao salvar(@RequestBody TelegramService.Entrada entrada) {
        service.salvar(entrada);
        return service.situacao();
    }

    @PostMapping("/conversas")
    public List<TelegramService.Conversa> conversas(@RequestBody Map<String, String> corpo) {
        return service.conversas(corpo.get("token"));
    }

    @GetMapping("/previa")
    public Map<String, String> previa() {
        return Map.of("texto", service.previa());
    }

    @PostMapping("/testar")
    public void testar() {
        service.testar();
    }
}
