package com.storebase.controller;

import com.storebase.model.Produto;
import com.storebase.model.SituacaoEstoque;
import com.storebase.service.ProdutoService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/estoque")
@PreAuthorize("hasAnyRole('ADMINISTRADOR','GERENTE_ESTOQUE')")
public class EstoqueController {

    @Autowired
    private ProdutoService produtoService;

    @GetMapping
    public Map<String, Object> listarEstoque() {
        List<Produto> todos = produtoService.listarTodos();

        List<Map<String, Object>> items   = new ArrayList<>();
        List<Map<String, Object>> alertas = new ArrayList<>();

        for (Produto p : todos) {
            SituacaoEstoque status = p.getSituacaoEstoque();

            Map<String, Object> item = new LinkedHashMap<>();
            item.put("produtoId",   p.getId());
            item.put("nomeProduto", p.getNome());
            item.put("codigo",      p.getCodigo());
            item.put("categoria",   p.getCategoria());
            item.put("quantidade",  p.getQuantidadeEstoque());
            item.put("estoqueMinimo", p.getEstoqueMinimo());
            item.put("status",      status);

            items.add(item);
            if (status != SituacaoEstoque.OK) alertas.add(item);
        }

        Map<String, Object> result = new HashMap<>();
        result.put("items",   items);
        result.put("alertas", alertas);
        return result;
    }

    @PostMapping("/entrada")
    public Map<String, Object> registrarEntrada(@RequestBody Map<String, Integer> body) {
        int produtoId  = body.get("produtoId");
        int quantidade = body.get("quantidade");
        produtoService.registrarEntrada(produtoId, quantidade);
        Produto p = produtoService.buscarPorId(produtoId);
        return Map.of("produtoId", p.getId(), "novaQuantidade", p.getQuantidadeEstoque());
    }

    @PostMapping("/ajuste")
    public Map<String, Object> ajustarEstoque(@RequestBody Map<String, Integer> body) {
        int produtoId  = body.get("produtoId");
        int quantidade = body.get("quantidade");
        Produto p = produtoService.buscarAtivoPorId(produtoId);
        p.setQuantidadeEstoque(quantidade);
        produtoService.atualizar(p);
        return Map.of("produtoId", p.getId(), "novaQuantidade", quantidade);
    }
}
