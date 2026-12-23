package com.storebase.controller;

import com.storebase.repository.ReajusteRepository;
import com.storebase.security.Acesso;
import com.storebase.service.ReajusteService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/reajustes")
@PreAuthorize(Acesso.REAJUSTE_PRECOS)
public class ReajusteController {

    @Autowired
    private ReajusteService reajusteService;

    @GetMapping("/opcoes")
    public ReajusteRepository.Opcoes opcoes() {
        return reajusteService.opcoes();
    }

    @PostMapping("/previa")
    public List<ReajusteService.Linha> previa(@RequestBody ReajusteService.Pedido pedido) {
        return reajusteService.simular(pedido);
    }

    @PostMapping
    public Map<String, Integer> aplicar(@RequestBody ReajusteService.Pedido pedido) {
        return Map.of("alterados", reajusteService.aplicar(pedido));
    }
}
