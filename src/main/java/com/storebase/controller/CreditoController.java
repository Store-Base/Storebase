package com.storebase.controller;

import java.math.BigDecimal;
import com.storebase.model.CreditoCliente;
import com.storebase.security.Acesso;
import com.storebase.service.CreditoService;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/clientes/{clienteId}/credito")
@PreAuthorize(Acesso.ADMINISTRADOR)
public class CreditoController {

    @Autowired
    private CreditoService creditoService;

    public record Lancamento(BigDecimal valor, String observacao) {
    }

    public record Limite(BigDecimal limite) {
    }

    @GetMapping
    @PreAuthorize(Acesso.LER_CLIENTES)
    public CreditoCliente consultar(@PathVariable int clienteId) {
        return creditoService.consultar(clienteId);
    }

    @Operation(summary = "Gera credito, com valor positivo, ou retira, com valor negativo")
    @PostMapping
    public CreditoCliente lancar(@PathVariable int clienteId, @RequestBody Lancamento lancamento,
                                 Authentication usuario) {
        creditoService.lancar(clienteId, lancamento.valor(), lancamento.observacao(),
                Integer.parseInt(usuario.getName()));
        return creditoService.consultar(clienteId);
    }

    @Operation(summary = "Define o saldo maximo do cliente. Nulo tira o limite")
    @PutMapping("/limite")
    public CreditoCliente definirLimite(@PathVariable int clienteId, @RequestBody Limite limite) {
        creditoService.definirLimite(clienteId, limite.limite());
        return creditoService.consultar(clienteId);
    }
}
