package com.storebase.controller;

import com.storebase.model.Comparativo;
import com.storebase.model.CurvaAbc;
import com.storebase.model.Produto;
import com.storebase.model.RelatorioServicos;
import com.storebase.model.RelatorioVendas;
import com.storebase.security.Acesso;
import com.storebase.service.ComparativoService;
import com.storebase.service.CurvaAbcService;
import com.storebase.service.FuncionarioService;
import com.storebase.service.RelatorioService;
import com.storebase.service.RelatorioVendasService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/relatorios")
@PreAuthorize(Acesso.ADMINISTRADOR) // rota nova sem regra propria fica fechada
public class RelatorioController {

    @Autowired
    private RelatorioService relatorioService;

    @Autowired
    private RelatorioVendasService relatorioVendasService;

    @Autowired
    private CurvaAbcService curvaAbcService;

    @Autowired
    private ComparativoService comparativoService;

    @Autowired
    private FuncionarioService funcionarioService;

    @GetMapping("/comparativo")
    @PreAuthorize(Acesso.RELATORIO_COMPARATIVO)
    public Comparativo compararLojas(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataInicio,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataFim,
            @RequestParam(required = false) List<Integer> empresas,
            Authentication usuario) {
        return comparativoService.gerar(funcionarioService.buscarPorId(Integer.parseInt(usuario.getName())), empresas,
                dataInicio, dataFim);
    }

    @GetMapping("/vendas")
    @PreAuthorize(Acesso.RELATORIO_VENDAS)
    public RelatorioVendas gerarRelatorioVendas(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataInicio,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataFim) {
        return relatorioVendasService.gerar(dataInicio, dataFim);
    }

    @GetMapping("/servicos")
    @PreAuthorize(Acesso.RELATORIO_VENDAS)
    public RelatorioServicos gerarRelatorioServicos(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataInicio,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataFim) {
        return relatorioService.gerarServicos(dataInicio, dataFim);
    }

    @GetMapping("/curva-abc")
    @PreAuthorize(Acesso.RELATORIO_CURVA_ABC)
    public CurvaAbc gerarCurvaAbc(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataInicio,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataFim) {
        return curvaAbcService.gerar(dataInicio, dataFim);
    }

    @GetMapping("/estoque")
    @PreAuthorize(Acesso.RELATORIO_ESTOQUE)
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
    @PreAuthorize(Acesso.RELATORIO_FATURAMENTO)
    public List<Map<String, Object>> calcularFaturamentoPorAno(
            @RequestParam int ano) {
        return relatorioService.listarFaturamentoPorAno(ano);
    }

    @GetMapping("/produtos")
    @PreAuthorize(Acesso.RELATORIO_PRODUTOS)
    public List<Map<String, Object>> listarProdutosPorPeriodo(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataInicio,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataFim) {
        return relatorioService.listarProdutosPorPeriodo(dataInicio, dataFim);
    }

    @GetMapping("/clientes")
    @PreAuthorize(Acesso.RELATORIO_CLIENTES)
    public List<Map<String, Object>> listarClientesComHistorico(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataInicio,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataFim) {
        return relatorioService.listarClientesComHistorico(dataInicio, dataFim);
    }

    @GetMapping("/produtos-mais-vendidos")
    @PreAuthorize(Acesso.RELATORIO_MAIS_VENDIDOS)
    public List<Map<String, Object>> listarMaisVendidos(
            @RequestParam(defaultValue = "10") int limite,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataInicio,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataFim) {
        return relatorioService.listarMaisVendidos(limite, dataInicio, dataFim);
    }
}
