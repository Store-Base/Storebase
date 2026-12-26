package com.storebase.controller;

import com.storebase.repository.ImpressaoRepository;
import com.storebase.security.Acesso;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** A marca de impresso. So guarda numeros: o documento em si continua protegido pela tela de cada um. */
@RestController
@RequestMapping("/impressoes")
@PreAuthorize(Acesso.IMPRESSAO_LOTE)
public class ImpressaoController {

    public enum Tipo {PEDIDO, ORDEM, NFE, NFCE}

    public record Marca(Tipo tipo, List<Integer> ids) {
    }

    @Autowired
    private ImpressaoRepository repository;

    @GetMapping
    public List<Integer> impressos(@RequestParam Tipo tipo) {
        return repository.impressos(tipo.name());
    }

    @PostMapping
    public void marcar(@RequestBody Marca marca, Authentication usuario) {
        if (marca.tipo() == null || marca.ids() == null || marca.ids().size() > 500
                || marca.ids().stream().anyMatch(id -> id == null)) {
            throw new IllegalArgumentException("Informe o que foi impresso.");
        }
        repository.marcar(marca.tipo().name(), marca.ids(), Integer.parseInt(usuario.getName()));
    }
}
