package com.storebase.controller;

import com.storebase.model.NotaFornecedor;
import com.storebase.security.Acesso;
import com.storebase.service.NotaFornecedorService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/notas-fornecedor")
@PreAuthorize(Acesso.NOTA_FORNECEDORES)
public class NotaFornecedorController {

    @Autowired
    private NotaFornecedorService service;

    @GetMapping
    public List<NotaFornecedor> avaliar(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataInicio,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataFim) {
        return service.avaliar(dataInicio, dataFim);
    }
}
