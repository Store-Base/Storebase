package com.storebase.controller;

import com.storebase.model.ModeloDocumento;
import com.storebase.security.Acesso;
import com.storebase.service.ModeloDocumentoService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/modelo-documento")
@PreAuthorize(Acesso.PERSONALIZACAO)
public class ModeloDocumentoController {

    @Autowired
    private ModeloDocumentoService service;

    /** Quem baixa ou envia um documento precisa do modelo, mesmo sem poder muda-lo. */
    @GetMapping
    @PreAuthorize(Acesso.TODOS)
    public ModeloDocumento.Situacao buscar() {
        return service.buscar();
    }

    @PutMapping
    public ModeloDocumento.Situacao salvar(@RequestBody ModeloDocumento modelo) {
        service.salvar(modelo);
        return service.buscar();
    }
}
