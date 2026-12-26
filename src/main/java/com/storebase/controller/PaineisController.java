package com.storebase.controller;

import com.storebase.model.Paineis.LucroCliente;
import com.storebase.model.Paineis.Motivo;
import com.storebase.model.Paineis.PainelTv;
import com.storebase.model.Paineis.Regiao;
import com.storebase.model.Paineis.RelatorioDevolucoes;
import com.storebase.security.Acesso;
import com.storebase.service.PaineisService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
public class PaineisController {

    @Autowired
    private PaineisService service;

    @GetMapping("/painel-tv")
    @PreAuthorize(Acesso.PAINEL_TV)
    public PainelTv painelTv() {
        return service.painelTv();
    }

    @GetMapping("/mapa-clientes")
    @PreAuthorize(Acesso.MAPA_CLIENTES)
    public List<Regiao> regioes(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataInicio,
                                @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataFim) {
        return service.regioes(dataInicio, dataFim);
    }

    @GetMapping("/lucro-clientes")
    @PreAuthorize(Acesso.LUCRO_CLIENTE)
    public List<LucroCliente> lucro(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataInicio,
                                    @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataFim) {
        return service.lucroPorCliente(dataInicio, dataFim);
    }

    @GetMapping("/motivos-devolucao")
    @PreAuthorize(Acesso.ESCOLHER_MOTIVO_DEVOLUCAO)
    public List<Motivo> motivos() {
        return service.motivos();
    }

    @PostMapping("/motivos-devolucao")
    @PreAuthorize(Acesso.MOTIVOS_DEVOLUCAO)
    public List<Motivo> incluir(@RequestBody Motivo motivo) {
        return service.incluirMotivo(motivo.nome());
    }

    @PutMapping("/motivos-devolucao/{id}")
    @PreAuthorize(Acesso.MOTIVOS_DEVOLUCAO)
    public List<Motivo> atualizar(@PathVariable int id, @RequestBody Motivo motivo) {
        return service.atualizarMotivo(id, motivo);
    }

    @GetMapping("/motivos-devolucao/relatorio")
    @PreAuthorize(Acesso.MOTIVOS_DEVOLUCAO)
    public RelatorioDevolucoes relatorio(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataInicio,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataFim) {
        return service.devolucoes(dataInicio, dataFim);
    }
}
