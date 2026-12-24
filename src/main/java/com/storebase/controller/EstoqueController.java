package com.storebase.controller;

import com.storebase.model.EstoqueMinimo;
import com.storebase.model.Produto;
import com.storebase.model.SituacaoEstoque;
import com.storebase.security.Acesso;
import com.storebase.service.EstoqueMinimoService;
import com.storebase.service.ProdutoService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/estoque")
@PreAuthorize(Acesso.ESTOQUE)
public class EstoqueController {

    @Autowired
    private ProdutoService produtoService;

    @Autowired
    private EstoqueMinimoService minimoService;

    @GetMapping("/{produtoId}/minimos")
    public EstoqueMinimo listarMinimos(@PathVariable int produtoId) {
        return minimoService.buscar(produtoId);
    }

    public record Minimos(List<EstoqueMinimo.Escolha> minimos) {
    }

    @PutMapping("/{produtoId}/minimos")
    public EstoqueMinimo salvarMinimos(@PathVariable int produtoId, @RequestBody Minimos dados) {
        minimoService.salvar(produtoId, dados.minimos());
        return minimoService.buscar(produtoId);
    }

    @GetMapping
    public Map<String, Object> listarEstoque() {
        List<Produto> todos = produtoService.listarTodos();

        List<Map<String, Object>> items   = new ArrayList<>();
        List<Map<String, Object>> alertas = new ArrayList<>();

        for (Produto p : todos) {
            if (p.isKit()) {
                continue; // o kit nao tem estoque proprio
            }
            SituacaoEstoque status = p.getSituacaoEstoque();

            Map<String, Object> item = new LinkedHashMap<>();
            item.put("produtoId",   p.getId());
            item.put("nomeProduto", p.getNome());
            item.put("codigo",      p.getCodigo());
            item.put("categoria",   p.getCategoria());
            item.put("quantidade",  p.getQuantidadeEstoque());
            item.put("estoqueMinimo", p.minimoDaLoja());
            item.put("status",      status);

            items.add(item);
            if (status != SituacaoEstoque.OK) alertas.add(item);
        }

        Map<String, Object> result = new HashMap<>();
        result.put("items",   items);
        result.put("alertas", alertas);
        return result;
    }

    /** Na entrada, a quantidade que chegou; no ajuste, a quantidade contada. */
    public record Movimento(int produtoId, int quantidade, String motivo) {
    }

    @PostMapping("/entrada")
    public Map<String, Object> registrarEntrada(@RequestBody Movimento movimento) {
        produtoService.registrarEntrada(movimento.produtoId(), movimento.quantidade(), movimento.motivo());
        return resposta(movimento.produtoId());
    }

    @PostMapping("/ajuste")
    public Map<String, Object> ajustarEstoque(@RequestBody Movimento movimento) {
        produtoService.ajustarEstoque(movimento.produtoId(), movimento.quantidade(), movimento.motivo());
        return resposta(movimento.produtoId());
    }

    private Map<String, Object> resposta(int produtoId) {
        return Map.of("produtoId", produtoId,
                "novaQuantidade", produtoService.buscarPorId(produtoId).getQuantidadeEstoque());
    }
}
