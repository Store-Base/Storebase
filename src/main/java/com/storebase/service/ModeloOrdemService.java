package com.storebase.service;

import com.storebase.model.ModeloOrdem;
import com.storebase.model.OrdemServico;
import com.storebase.model.Produto;
import com.storebase.repository.ModeloOrdemRepository;
import com.storebase.repository.OrdemServicoRepository;
import com.storebase.util.Quantidade;
import com.storebase.util.TextoUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Os modelos de ordem e a lista de conferencia das ordens. */
@Service
public class ModeloOrdemService {

    private static final int MAXIMO_PASSOS = 50;

    @Autowired
    private ModeloOrdemRepository repository;

    @Autowired
    private OrdemServicoRepository ordemRepository;

    @Autowired
    private OrdemServicoService ordemService;

    @Autowired
    private ProdutoService produtoService;

    public List<ModeloOrdem> listar() {
        return repository.listar();
    }

    @Transactional
    public int criar(ModeloOrdem dados) {
        ModeloOrdem modelo = preparar(dados, 0);
        int id = repository.inserir(modelo);
        repository.gravarItens(id, modelo);
        return id;
    }

    @Transactional
    public void atualizar(int id, ModeloOrdem dados) {
        ModeloOrdem modelo = preparar(dados, id);
        if (repository.atualizar(id, modelo) == 0) {
            throw new IllegalArgumentException("Modelo não encontrado.");
        }
        repository.gravarItens(id, modelo);
    }

    public void excluir(int id) {
        if (repository.desativar(id) == 0) {
            throw new IllegalArgumentException("Modelo não encontrado.");
        }
    }

    private ModeloOrdem preparar(ModeloOrdem m, int id) {
        String nome = TextoUtil.limitar(m.nome(), 80);
        if (nome == null) {
            throw new IllegalArgumentException("Dê um nome ao modelo.");
        }
        if (repository.nomeUsado(nome, id)) {
            throw new IllegalArgumentException("Já existe um modelo com este nome.");
        }
        Set<Integer> produtos = new HashSet<>();
        List<ModeloOrdem.Peca> pecas = (m.itens() == null ? List.<ModeloOrdem.Peca>of() : m.itens()).stream().map(i -> {
            if (i.quantidade() == null || i.quantidade().signum() <= 0) {
                throw new IllegalArgumentException("A quantidade de cada peça deve ser maior que zero.");
            }
            if (!produtos.add(i.produtoId())) {
                throw new IllegalArgumentException("A mesma peça aparece duas vezes.");
            }
            Produto produto = produtoService.buscarAtivoPorId(i.produtoId());
            return new ModeloOrdem.Peca(produto.getId(), produto.getNome(), Quantidade.aceitar(i.quantidade()),
                    produto.getPrecoVenda());
        }).toList();
        return new ModeloOrdem(id, nome, TextoUtil.limitar(m.equipamento(), 160),
                TextoUtil.limitar(m.defeito(), 1000), TextoUtil.limitar(m.servico(), 1000),
                OrdemServicoService.garantia(m.garantiaDias()), pecas, ordemService.servicos(m.servicos()),
                passos(m.conferencia()));
    }

    private static List<String> passos(List<String> textos) {
        if (textos == null) {
            return List.of();
        }
        List<String> passos = textos.stream().map(t -> TextoUtil.limitar(t, 200)).filter(t -> t != null).toList();
        if (passos.size() > MAXIMO_PASSOS) {
            throw new IllegalArgumentException("A lista de conferência aceita até " + MAXIMO_PASSOS + " itens.");
        }
        return passos;
    }

    // --- conferencia da ordem ---

    public List<ModeloOrdem.Conferencia> conferencia(int ordemId) {
        ordemService.buscar(ordemId);
        return repository.conferencia(ordemId);
    }

    @Transactional
    public void incluir(int ordemId, ModeloOrdem.NovaConferencia nova) {
        abrirParaMudar(ordemId);
        String texto = TextoUtil.limitar(nova.texto(), 200);
        if (texto == null) {
            throw new IllegalArgumentException("Escreva o que conferir.");
        }
        repository.incluirConferencia(ordemId, texto);
    }

    @Transactional
    public void marcar(int ordemId, int id, boolean feito, int funcionarioId) {
        abrirParaMudar(ordemId);
        if (repository.marcarConferencia(ordemId, id, feito ? funcionarioId : null) == 0) {
            throw new IllegalArgumentException("Item da conferência não encontrado.");
        }
    }

    @Transactional
    public void remover(int ordemId, int id) {
        abrirParaMudar(ordemId);
        if (repository.removerConferencia(ordemId, id) == 0) {
            throw new IllegalArgumentException("Item da conferência não encontrado.");
        }
    }

    private OrdemServico abrirParaMudar(int ordemId) {
        ordemRepository.travar(ordemId);
        return ordemService.buscarAberta(ordemId);
    }
}
