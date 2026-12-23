package com.storebase.controller;

import com.storebase.model.CurvaAbc;
import com.storebase.model.Produto;
import com.storebase.model.RelatorioVendas;
import com.storebase.service.CurvaAbcService;
import com.storebase.service.RelatorioService;
import com.storebase.service.RelatorioVendasService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/relatorios")
@PreAuthorize("hasRole('ADMINISTRADOR')")
public class RelatorioController {

    @Autowired
    private RelatorioService relatorioService;

    @Autowired
    private RelatorioVendasService relatorioVendasService;

    @Autowired
    private CurvaAbcService curvaAbcService;

    @GetMapping("/vendas")
    public RelatorioVendas gerarRelatorioVendas(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataInicio,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataFim) {
        return relatorioVendasService.gerar(dataInicio, dataFim);
    }

    @GetMapping("/curva-abc")
    public CurvaAbc gerarCurvaAbc(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataInicio,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataFim) {
        return curvaAbcService.gerar(dataInicio, dataFim);
    }

    @GetMapping("/estoque")
    public List<Map<String, Object>> listarEstoque() {
        List<Produto> produtos = relatorioService.listarEstoque();
        List<Map<String, Object>> result = new ArrayList<>();
        for (Produto p : produtos) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("nomeProduto", p.getNome());
            m.put("codigo", p.getCodigo());
            m.put("quantidade", p.getQuantidadeEstoque());
            m.put("status", p.getSituacaoEstoque());
            result.add(m);
        }
        return result;
    }

    @GetMapping("/faturamento")
    public List<Map<String, Object>> calcularFaturamentoPorAno(
            @RequestParam int ano) {
        return relatorioService.listarFaturamentoPorAno(ano);
    }

    @GetMapping("/produtos")
    public List<Map<String, Object>> listarProdutosPorPeriodo(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataInicio,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataFim) {
        return relatorioService.listarProdutosPorPeriodo(dataInicio, dataFim);
    }

    @GetMapping("/clientes")
    public List<Map<String, Object>> listarClientesComHistorico(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataInicio,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataFim) {
        return relatorioService.listarClientesComHistorico(dataInicio, dataFim);
    }

    @GetMapping("/produtos-mais-vendidos")
    public List<Map<String, Object>> listarMaisVendidos(
            @RequestParam(defaultValue = "10") int limite,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataInicio,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataFim) {
        return relatorioService.listarMaisVendidos(limite, dataInicio, dataFim);
    }
}
