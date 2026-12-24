package com.storebase.service;

import com.storebase.model.EstoqueMinimo;
import com.storebase.model.Loja;
import com.storebase.model.Produto;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.repository.EstoqueMinimoRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Estoque minimo proprio de cada loja. */
@Service
public class EstoqueMinimoService {

    private static final int MAXIMO = 1_000_000;

    @Autowired
    private EstoqueMinimoRepository repository;

    @Autowired
    private ProdutoService produtoService;

    @Autowired
    private LojaService lojaService;

    @Autowired
    private AuditoriaService auditoria;

    public EstoqueMinimo buscar(int produtoId) {
        Produto produto = comEstoque(produtoId);
        return new EstoqueMinimo(produtoId, produto.getNome(), produto.getEstoqueMinimo(),
                lojaService.ativas().stream()
                        .map(loja -> repository.buscar(produtoId, loja.id(), loja.nome())).toList());
    }

    @Transactional
    public void salvar(int produtoId, List<EstoqueMinimo.Escolha> escolhas) {
        comEstoque(produtoId);
        if (escolhas == null) {
            throw new IllegalArgumentException("Informe os mínimos das lojas.");
        }
        List<Integer> ativas = lojaService.ativas().stream().map(Loja::id).toList();
        for (EstoqueMinimo.Escolha escolha : escolhas) {
            if (!ativas.contains(escolha.lojaId())) {
                throw new IllegalArgumentException("Escolha uma loja ativa.");
            }
            Integer minimo = escolha.minimo();
            if (minimo != null && (minimo < 0 || minimo > MAXIMO)) {
                throw new IllegalArgumentException("Estoque mínimo inválido.");
            }
            AuditoriaService.Foto antes = auditoria.fotografar(Entidade.ESTOQUE_MINIMO,
                    produtoId + "-" + escolha.lojaId());
            if (minimo == null) {
                repository.apagar(produtoId, escolha.lojaId());
            } else {
                repository.gravar(produtoId, escolha.lojaId(), minimo);
            }
            auditoria.registrar(antes);
        }
    }

    private Produto comEstoque(int produtoId) {
        Produto produto = produtoService.buscarPorId(produtoId);
        if (produto.isKit()) {
            throw new IllegalArgumentException("Kit não tem estoque próprio.");
        }
        return produto;
    }
}
