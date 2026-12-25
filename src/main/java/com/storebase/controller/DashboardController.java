package com.storebase.controller;

import com.storebase.model.PainelTributos;
import com.storebase.model.VendasPeriodo;
import com.storebase.repository.DashboardRepository;
import com.storebase.service.TributosVendaService;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/dashboard")
public class DashboardController {

    @Autowired
    private DashboardRepository dashboardRepository;

    @Autowired
    private TributosVendaService tributosService;

    @GetMapping("/stats")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    public Map<String, Object> getAdminStats() {
        return dashboardRepository.getAdminStats();
    }

    @Operation(summary = "Vendas do periodo, no total e por dia",
            description = "O administrador ve as da loja; o vendedor, so as dele. Os numeros sao os do relatorio de vendas.")
    @GetMapping("/vendas-periodo")
    @PreAuthorize("hasAnyRole('ADMINISTRADOR', 'VENDEDOR')")
    public VendasPeriodo getVendasPeriodo(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataInicio,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataFim, Authentication auth) {
        if (dataInicio.isAfter(dataFim)) {
            throw new IllegalArgumentException("A data inicial não pode passar da final.");
        }
        boolean administrador = auth.getAuthorities().stream()
                .anyMatch(autoridade -> "ROLE_ADMINISTRADOR".equals(autoridade.getAuthority()));
        return VendasPeriodo.de(dashboardRepository.getVendasPorDia(dataInicio, dataFim,
                administrador ? null : funcIdDoToken(auth)));
    }

    @GetMapping("/ultimas-vendas")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    public List<Map<String, Object>> getUltimasVendas() {
        return dashboardRepository.getUltimasVendas(5);
    }

    @Operation(summary = "Receita e tributos gravados nas vendas do periodo",
            description = "receitaLiquida soma todas as vendas do periodo; receitaComTributo, so os itens com "
                    + "tributo gravado. As duas ja vem com o desconto e sem os juros.")
    @GetMapping("/tributos")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    public PainelTributos getTributos(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataInicio,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataFim) {
        return tributosService.somarPeriodo(dataInicio, dataFim);
    }

    @GetMapping("/stats-vendedor")
    @PreAuthorize("hasRole('VENDEDOR')")
    public Map<String, Object> getStatsVendedor(Authentication auth) {
        return dashboardRepository.getStatsVendedor(funcIdDoToken(auth));
    }

    @GetMapping("/minhas-vendas")
    @PreAuthorize("hasRole('VENDEDOR')")
    public List<Map<String, Object>> getMinhasVendas(Authentication auth) {
        return dashboardRepository.getMinhasVendas(funcIdDoToken(auth), 5);
    }

    @GetMapping("/stats-estoque")
    @PreAuthorize("hasRole('GERENTE_ESTOQUE')")
    public Map<String, Object> getStatsEstoque() {
        return dashboardRepository.getStatsEstoque();
    }

    @GetMapping("/valor-estoque")
    @PreAuthorize("hasRole('GERENTE_ESTOQUE')")
    public List<Map<String, Object>> getValorDoEstoque() {
        return dashboardRepository.getValorDoEstoque();
    }

    /**
     * Id do funcionario autenticado, lido do subject do JWT. Nunca de parametro
     * da requisicao: isso impede um vendedor de ver o dashboard de um colega
     * trocando o numero na URL.
     */
    private int funcIdDoToken(Authentication auth) {
        return Integer.parseInt(auth.getName());
    }
}
