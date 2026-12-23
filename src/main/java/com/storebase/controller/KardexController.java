package com.storebase.controller;

import com.storebase.model.Kardex;
import com.storebase.security.Acesso;
import com.storebase.service.KardexService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

/** Historico do estoque: por produto e o resumo de todos. */
@RestController
@RequestMapping("/relatorios")
@PreAuthorize(Acesso.ADMINISTRADOR) // rota nova sem regra propria fica fechada
public class KardexController {

    @Autowired
    private KardexService kardexService;

    @GetMapping("/kardex")
    @PreAuthorize(Acesso.RELATORIO_KARDEX)
    public Kardex gerar(@RequestParam int produtoId,
                        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataInicio,
                        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataFim) {
        return kardexService.gerar(produtoId, dataInicio, dataFim);
    }

    @GetMapping("/movimentacao-estoque")
    @PreAuthorize(Acesso.RELATORIO_MOVIMENTACAO)
    public List<Kardex.Resumo> resumir(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataInicio,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataFim) {
        return kardexService.resumir(dataInicio, dataFim);
    }
}
