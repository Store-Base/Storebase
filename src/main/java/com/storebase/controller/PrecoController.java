package com.storebase.controller;

import com.storebase.model.Cartao;
import com.storebase.model.Precos;
import com.storebase.security.Acesso;
import com.storebase.service.PrecoService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/precos")
public class PrecoController {

    @Autowired
    private PrecoService service;

    public record NovoPreco(BigDecimal preco) {
    }

    @GetMapping("/taxas")
    @PreAuthorize(Acesso.LER_TAXAS)
    public List<Cartao.Operadora> taxas() {
        return service.taxas();
    }

    @PostMapping("/aplicar/{produtoId}")
    @PreAuthorize(Acesso.APLICAR_PRECO)
    public ResponseEntity<Void> aplicar(@PathVariable int produtoId, @RequestBody NovoPreco novo) {
        service.aplicarPreco(produtoId, novo.preco());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/lucro")
    @PreAuthorize(Acesso.LUCRO_NA_HORA)
    public Precos.Lucro lucro(@RequestBody Precos.PedidoLucro pedido) {
        return service.lucro(pedido);
    }

    @GetMapping("/curva")
    @PreAuthorize(Acesso.LER_CURVA)
    public Precos.Curva curva() {
        return service.curva();
    }

    @PostMapping("/curva/recalcular")
    @PreAuthorize(Acesso.PRODUTOS)
    public ResponseEntity<Void> recalcular() {
        service.recalcularCurva();
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/curva")
    @PreAuthorize(Acesso.PRODUTOS)
    public ResponseEntity<Void> configurar(@RequestBody Precos.ConfiguracaoCurva configuracao) {
        service.configurarCurva(configuracao);
        return ResponseEntity.noContent().build();
    }
}
