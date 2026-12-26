package com.storebase.service;

import com.storebase.model.LeveJunto;
import com.storebase.repository.LeveJuntoRepository;
import com.storebase.repository.ProdutoRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class LeveJuntoService {

    /** Sugestoes mostradas de uma vez. */
    private static final int MAXIMO = 3;

    @Autowired
    private LeveJuntoRepository repository;

    @Autowired
    private ProdutoRepository produtoRepository;

    @Autowired
    private RecursosVendaService recursosService;

    public List<LeveJunto.Par> listar() {
        return repository.listar();
    }

    public void adicionar(int produtoId, int sugeridoId) {
        RecursosVendaService.exigir(recursosService.buscar().leveJunto(), "Leve junto");
        if (produtoId == sugeridoId) {
            throw new IllegalArgumentException("Escolha dois produtos diferentes.");
        }
        for (int id : new int[] {produtoId, sugeridoId}) {
            if (produtoRepository.buscarPorId(id).isEmpty()) {
                throw new IllegalArgumentException("Produto não encontrado com id: " + id);
            }
        }
        repository.inserir(produtoId, sugeridoId);
    }

    public void excluir(int produtoId, int sugeridoId) {
        repository.excluir(produtoId, sugeridoId);
    }

    /** Desligado, ou com o carrinho vazio, nao sugere nada. */
    public List<LeveJunto.Sugestao> sugerir(List<Integer> carrinho) {
        if (carrinho.isEmpty() || !recursosService.buscar().leveJunto()) {
            return List.of();
        }
        if (carrinho.size() > 200) {
            carrinho = carrinho.subList(0, 200);
        }
        Set<Integer> usados = new HashSet<>(carrinho);
        return repository.sugerir(carrinho).stream()
                .filter(sugestao -> usados.add(sugestao.produtoId()))
                .filter(sugestao -> produtoRepository.buscarPorId(sugestao.produtoId())
                        .filter(p -> p.isAtivo() && p.getQuantidadeEstoque().signum() > 0).isPresent())
                .limit(MAXIMO)
                .toList();
    }
}
