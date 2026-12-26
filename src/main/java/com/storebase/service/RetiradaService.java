package com.storebase.service;

import com.storebase.util.Quantidade;
import com.storebase.model.Retirada;
import com.storebase.model.Venda;
import com.storebase.repository.DevolucaoRepository;
import com.storebase.repository.RetiradaRepository;
import com.storebase.repository.VendaRepository;
import com.storebase.util.TextoUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Retirada aos poucos. O estoque ja saiu na venda; aqui fica o que o cliente ainda nao levou.
 */
@Service
public class RetiradaService {

    @Autowired
    private RetiradaRepository repository;

    @Autowired
    private VendaRepository vendaRepository;

    @Autowired
    private DevolucaoRepository devolucaoRepository;

    public List<Retirada.Aberta> abertas() {
        return repository.abertas();
    }

    public Retirada.Situacao situacao(int vendaId) {
        buscarVenda(vendaId);
        return new Retirada.Situacao(vendaId, repository.marcada(vendaId), repository.saldos(vendaId),
                repository.listar(vendaId));
    }

    @Transactional
    public void marcar(int vendaId, int funcionarioId) {
        devolucaoRepository.travarVenda(vendaId);
        if (buscarVenda(vendaId).isCancelada()) {
            throw new IllegalArgumentException("Este pedido de venda foi cancelado.");
        }
        repository.marcar(vendaId, funcionarioId);
    }

    @Transactional
    public void desmarcar(int vendaId) {
        devolucaoRepository.travarVenda(vendaId);
        if (!repository.desmarcar(vendaId)) {
            throw new IllegalArgumentException("Este pedido já tem retirada registrada e continua na lista.");
        }
    }

    @Transactional
    public Retirada.Situacao registrar(int vendaId, Retirada.Pedido pedido, int funcionarioId) {
        // Travada antes de ler o saldo: outra retirada ou uma devolucao ao mesmo tempo espera.
        devolucaoRepository.travarVenda(vendaId);
        if (buscarVenda(vendaId).isCancelada()) {
            throw new IllegalArgumentException("Este pedido de venda foi cancelado.");
        }
        if (!repository.marcada(vendaId)) {
            throw new IllegalArgumentException("Este pedido não está marcado para retirada em partes.");
        }
        List<Retirada.Item> itens = pedido.itens() == null ? List.of()
                : pedido.itens().stream().filter(item -> item.quantidade() != null && item.quantidade().signum() != 0).toList();
        if (itens.isEmpty()) {
            throw new IllegalArgumentException("Informe o que o cliente está levando.");
        }
        Map<Integer, Retirada.Saldo> saldos = repository.saldos(vendaId).stream()
                .collect(Collectors.toMap(Retirada.Saldo::produtoId, Function.identity()));
        Set<Integer> usados = new HashSet<>();
        for (Retirada.Item item : itens) {
            Retirada.Saldo saldo = saldos.get(item.produtoId());
            if (saldo == null || !usados.add(item.produtoId())) {
                throw new IllegalArgumentException("Este produto não faz parte do pedido de venda.");
            }
            if (item.quantidade().signum() < 0 || item.quantidade().compareTo(saldo.pendente()) > 0) {
                throw new IllegalArgumentException("Quantidade inválida para " + saldo.nome()
                        + ". Falta retirar: " + Quantidade.formatar(saldo.pendente()) + ".");
            }
        }
        int id = repository.inserir(vendaId, funcionarioId, TextoUtil.limitar(pedido.retiradoPor(), 120),
                TextoUtil.limitar(pedido.observacao(), 255));
        itens.forEach(item -> repository.inserirItem(id, item.produtoId(), item.quantidade()));
        return situacao(vendaId);
    }

    /** Retirada lancada por engano: o que saiu volta a ficar pendente. */
    @Transactional
    public Retirada.Situacao estornar(int retiradaId, int funcionarioId) {
        int vendaId = repository.vendaDaRetirada(retiradaId)
                .orElseThrow(() -> new IllegalArgumentException("Retirada não encontrada."));
        devolucaoRepository.travarVenda(vendaId);
        if (!repository.estornar(retiradaId, funcionarioId)) {
            throw new IllegalArgumentException("Esta retirada já foi estornada.");
        }
        return situacao(vendaId);
    }

    private Venda buscarVenda(int vendaId) {
        return vendaRepository.buscarPorId(vendaId)
                .orElseThrow(() -> new IllegalArgumentException("Pedido de venda nao encontrado com id: " + vendaId));
    }
}
