package com.storebase.controller;

import com.storebase.repository.StripeRepository.Cobranca;
import com.storebase.security.Acesso;
import com.storebase.service.StripeService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;

/** Cobranca pelo Stripe em modo de teste: no PDV, em Contas a receber e na tela das cobrancas. */
@RestController
@RequestMapping("/cobrancas-stripe")
public class StripeController {

    /** Quem cobra acompanha e desiste da propria cobranca. */
    private static final String USAR = Acesso.VENDER + " or " + Acesso.CONTAS_RECEBER + " or "
            + Acesso.COBRANCAS_STRIPE;

    @Autowired
    private StripeService service;

    @GetMapping("/situacao")
    @PreAuthorize(USAR)
    public StripeService.Situacao situacao() {
        return service.situacao();
    }

    @PutMapping("/configuracao")
    @PreAuthorize(Acesso.ADMINISTRADOR)
    public StripeService.Situacao salvar(@RequestBody StripeService.Entrada entrada) {
        service.salvar(entrada);
        return service.situacao();
    }

    @GetMapping
    @PreAuthorize(Acesso.COBRANCAS_STRIPE)
    public List<Cobranca> listar() {
        return service.ultimas();
    }

    @PostMapping("/contas/{id}")
    @PreAuthorize(Acesso.CONTAS_RECEBER)
    public Cobranca cobrarConta(@PathVariable int id, Authentication usuario) {
        return service.cobrarConta(id, Integer.parseInt(usuario.getName()));
    }

    public record Valor(BigDecimal valor) {
    }

    @PostMapping
    @PreAuthorize(Acesso.VENDER)
    public Cobranca cobrarValor(@RequestBody Valor pedido, Authentication usuario) {
        return service.cobrarValor(pedido.valor(), Integer.parseInt(usuario.getName()));
    }

    @PostMapping("/{id}/verificar")
    @PreAuthorize(USAR)
    public Cobranca verificar(@PathVariable int id) {
        return service.verificar(id);
    }

    @PostMapping("/{id}/cancelar")
    @PreAuthorize(USAR)
    public Cobranca cancelar(@PathVariable int id) {
        return service.cancelar(id);
    }

    public record Venda(int vendaId) {
    }

    @PostMapping("/{id}/venda")
    @PreAuthorize(Acesso.VENDER)
    public void ligarVenda(@PathVariable int id, @RequestBody Venda venda) {
        service.ligarVenda(id, venda.vendaId());
    }
}
