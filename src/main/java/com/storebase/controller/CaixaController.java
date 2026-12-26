package com.storebase.controller;

import java.math.BigDecimal;
import com.storebase.model.Caixa;
import com.storebase.security.Acesso;
import com.storebase.service.CaixaService;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.Collections;
import java.util.Map;

@RestController
@PreAuthorize(Acesso.CAIXA)
public class CaixaController {

    @Autowired
    private CaixaService caixaService;

    public record Abertura(BigDecimal valor) {
    }

    public record Lancamento(Caixa.Tipo tipo, BigDecimal valor, String motivo) {
    }

    public record Fechamento(BigDecimal valorContado, String observacao) {
    }

    @Operation(summary = "O caixa aberto, ou caixa nulo quando nao ha nenhum")
    @GetMapping("/caixa")
    public Map<String, Caixa> buscarAberto() {
        return Collections.singletonMap("caixa", caixaService.buscarAberto().orElse(null));
    }

    @Operation(summary = "So diz se ha caixa aberto, para o aviso no pedido de venda e a escolha de como o dinheiro volta")
    @GetMapping("/caixa/situacao")
    @PreAuthorize(Acesso.TODOS)
    public Map<String, Boolean> buscarSituacao() {
        return Map.of("aberto", caixaService.temCaixaAberto());
    }

    @PostMapping("/caixa/abrir")
    public ResponseEntity<Caixa> abrir(@RequestBody Abertura abertura, Authentication usuario) {
        return ResponseEntity.status(201).body(caixaService.abrir(
                exigir(abertura.valor(), "Informe o dinheiro que já está na gaveta."), id(usuario)));
    }

    @Operation(summary = "Reforco ou retirada de dinheiro, com valor positivo nos dois")
    @PostMapping("/caixa/movimentos")
    public Caixa movimentar(@RequestBody Lancamento lancamento, Authentication usuario) {
        return caixaService.movimentar(lancamento.tipo(), lancamento.valor(), lancamento.motivo(), id(usuario));
    }

    @PostMapping("/caixa/fechar")
    public Caixa fechar(@RequestBody Fechamento fechamento, Authentication usuario) {
        return caixaService.fechar(exigir(fechamento.valorContado(), "Informe o dinheiro contado."),
                fechamento.observacao(), id(usuario));
    }

    @GetMapping("/caixa/{id}")
    @PreAuthorize(Acesso.RELATORIO_CAIXA)
    public Caixa buscarPorId(@PathVariable int id) {
        return caixaService.buscarPorId(id);
    }

    @GetMapping("/relatorios/caixa")
    @PreAuthorize(Acesso.RELATORIO_CAIXA)
    public Caixa.Relatorio gerarRelatorio(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataInicio,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataFim) {
        return caixaService.gerarRelatorio(dataInicio, dataFim);
    }

    /** Nulo viraria zero, e um caixa seria fechado sem ninguem contar. */
    private static BigDecimal exigir(BigDecimal valor, String mensagem) {
        if (valor == null) {
            throw new IllegalArgumentException(mensagem);
        }
        return valor;
    }

    private static int id(Authentication usuario) {
        return Integer.parseInt(usuario.getName());
    }
}
