package com.storebase.controller;

import com.storebase.model.VendaPerdida;
import com.storebase.security.Acesso;
import com.storebase.service.VendaPerdidaService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
public class VendaPerdidaController {

    @Autowired
    private VendaPerdidaService service;

    @GetMapping("/motivos-perda")
    @PreAuthorize(Acesso.ORCAMENTOS + " or " + Acesso.CONFIGURACOES)
    public List<VendaPerdida.Motivo> motivos() {
        return service.motivos();
    }

    @PostMapping("/motivos-perda")
    @PreAuthorize(Acesso.CONFIGURACOES)
    public List<VendaPerdida.Motivo> criar(@RequestBody VendaPerdida.Motivo motivo) {
        service.criarMotivo(motivo.nome());
        return service.motivos();
    }

    @PutMapping("/motivos-perda/{id}")
    @PreAuthorize(Acesso.CONFIGURACOES)
    public List<VendaPerdida.Motivo> atualizar(@PathVariable int id, @RequestBody VendaPerdida.Motivo motivo) {
        service.atualizarMotivo(new VendaPerdida.Motivo(id, motivo.nome(), motivo.ativo()));
        return service.motivos();
    }

    @PostMapping("/orcamentos/{id}/perder")
    @PreAuthorize(Acesso.ORCAMENTOS)
    public ResponseEntity<Void> marcar(@PathVariable int id, @RequestBody VendaPerdida.Pedido pedido,
                                       Authentication usuario) {
        service.marcar(id, pedido, Integer.parseInt(usuario.getName()));
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/orcamentos/{id}/reabrir")
    @PreAuthorize(Acesso.ORCAMENTOS)
    public ResponseEntity<Void> reabrir(@PathVariable int id) {
        service.reabrir(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/relatorios/vendas-perdidas")
    @PreAuthorize(Acesso.RELATORIO_VENDAS_PERDIDAS)
    public VendaPerdida.Relatorio relatorio(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataInicio,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataFim) {
        return service.relatorio(dataInicio, dataFim);
    }
}
