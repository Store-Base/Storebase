package com.storebase.controller;

import com.storebase.model.Analise.Horario;
import com.storebase.model.Analise.Retrospectiva;
import com.storebase.model.Analise.VendaDoNumero;
import com.storebase.security.Acesso;
import com.storebase.service.AnaliseVendasService;
import com.storebase.service.AnaliseVendasService.Filtro;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/** Fica em /relatorios para valer tambem a consulta de outra empresa. */
@RestController
@RequestMapping("/relatorios")
public class AnaliseVendasController {

    /** A tela que mostra o numero, e o que a pessoa precisa ter para ver as vendas dele. */
    private static final Map<String, String> AUTORIDADE = Map.of(
            "VENDAS", "TELA_RELATORIO_VENDAS",
            "FATURAMENTO", "TELA_RELATORIO_FATURAMENTO",
            "CLIENTES", "TELA_RELATORIO_CLIENTES",
            "PRODUTOS", "TELA_RELATORIO_PRODUTOS",
            "MAIS_VENDIDOS", "TELA_RELATORIO_MAIS_VENDIDOS",
            "CURVA_ABC", "TELA_RELATORIO_CURVA_ABC",
            "HORARIOS", "TELA_RELATORIO_HORARIOS",
            "RETROSPECTIVA", "TELA_RELATORIO_RETROSPECTIVA");

    @Autowired
    private AnaliseVendasService service;

    /**
     * As vendas que compoem um numero. No dashboard, o administrador ve as da loja e o vendedor so as dele; nas demais
     * telas, vale o acesso a tela.
     */
    @GetMapping("/explicacao")
    @PreAuthorize(Acesso.TODOS)
    public List<VendaDoNumero> explicar(@RequestParam String origem,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataInicio,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataFim,
            @RequestParam(required = false) String documento, @RequestParam(required = false) Integer produtoId,
            @RequestParam(required = false) Integer dia, @RequestParam(required = false) Integer hora,
            @RequestParam(required = false) Integer vendedorId, @RequestParam(required = false) String forma,
            Authentication usuario) {
        Integer vendedor = vendedorId;
        if ("DASHBOARD".equals(origem)) {
            if (!tem(usuario, "ROLE_ADMINISTRADOR")) {
                if (!tem(usuario, "ROLE_VENDEDOR")) {
                    throw new AccessDeniedException("Sem acesso a estas vendas.");
                }
                vendedor = Integer.parseInt(usuario.getName());
            }
        } else if (!AUTORIDADE.containsKey(origem) || !tem(usuario, AUTORIDADE.get(origem))) {
            throw new AccessDeniedException("Sem acesso a estas vendas.");
        }
        return service.explicar(new Filtro(dataInicio, dataFim, vendedor, documento, produtoId, dia, hora, forma));
    }

    @GetMapping("/horarios")
    @PreAuthorize(Acesso.RELATORIO_HORARIOS)
    public List<Horario> horarios(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataInicio,
                                  @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataFim) {
        return service.horarios(dataInicio, dataFim);
    }

    @GetMapping("/retrospectiva")
    @PreAuthorize(Acesso.RELATORIO_RETROSPECTIVA)
    public Retrospectiva retrospectiva(@RequestParam int ano) {
        return service.retrospectiva(ano);
    }

    private static boolean tem(Authentication usuario, String autoridade) {
        return usuario.getAuthorities().stream().anyMatch(a -> autoridade.equals(a.getAuthority()));
    }
}
