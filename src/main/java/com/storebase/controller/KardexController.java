package com.storebase.controller;

import com.storebase.model.Kardex;
import com.storebase.service.KardexService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

/** Relatorios do estoque que o gerente de estoque tambem ve. Os outros ficam no RelatorioController. */
@RestController
@RequestMapping("/relatorios")
@PreAuthorize("hasAnyRole('ADMINISTRADOR','GERENTE_ESTOQUE')")
public class KardexController {

    @Autowired
    private KardexService kardexService;

    @GetMapping("/kardex")
    public Kardex gerar(@RequestParam int produtoId,
                        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataInicio,
                        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataFim) {
        return kardexService.gerar(produtoId, dataInicio, dataFim);
    }

    @GetMapping("/movimentacao-estoque")
    public List<Kardex.Resumo> resumir(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataInicio,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataFim) {
        return kardexService.resumir(dataInicio, dataFim);
    }
}
