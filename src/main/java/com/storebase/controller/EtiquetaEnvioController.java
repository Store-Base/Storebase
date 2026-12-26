package com.storebase.controller;

import com.storebase.model.Destinatario;
import com.storebase.repository.EtiquetaEnvioRepository;
import com.storebase.security.Acesso;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/etiquetas-envio")
@PreAuthorize(Acesso.ETIQUETAS_ENVIO)
public class EtiquetaEnvioController {

    @Autowired
    private EtiquetaEnvioRepository repository;

    @GetMapping
    public List<Destinatario> listar(@RequestParam(required = false) Integer venda) {
        return repository.listar(venda);
    }
}
