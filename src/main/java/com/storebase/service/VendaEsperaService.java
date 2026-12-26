package com.storebase.service;

import com.storebase.util.Quantidade;
import com.storebase.model.Autorizacao;
import com.storebase.model.Produto;
import com.storebase.model.VendaEspera;
import com.storebase.repository.ProdutoRepository;
import com.storebase.repository.VendaEsperaRepository;
import com.storebase.util.Dinheiro;
import com.storebase.util.TextoUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Venda em espera. Guardar nao mexe em estoque, caixa nem contas: isso tudo so acontece ao finalizar, pela
 * venda normal, com os precos e o estoque daquele momento.
 */
@Service
public class VendaEsperaService {

    private static final int MAXIMO_ITENS = 200;
    private static final String JA_SAIU = "Este pedido de venda já foi finalizado ou descartado.";

    @Autowired
    private VendaEsperaRepository esperaRepository;

    @Autowired
    private ProdutoRepository produtoRepository;

    @Autowired
    private ClienteService clienteService;

    @Autowired
    private AutorizacaoService autorizacaoService;

    public List<VendaEspera> listar() {
        return esperaRepository.listar();
    }

    public VendaEspera buscar(int id) {
        return esperaRepository.buscar(id).orElseThrow(() -> new IllegalArgumentException(JA_SAIU));
    }

    @Transactional
    public int guardar(VendaEspera.Pedido pedido, int funcionarioId) {
        Resumo resumo = conferir(pedido);
        return esperaRepository.inserir(pedido.clienteId(), resumo.identificacao(), resumo.unidades(),
                resumo.valorItens(), pedido.conteudo(), funcionarioId);
    }

    @Transactional
    public void atualizar(int id, VendaEspera.Pedido pedido, int funcionarioId) {
        Resumo resumo = conferir(pedido);
        if (esperaRepository.atualizar(id, pedido.clienteId(), resumo.identificacao(), resumo.unidades(),
                resumo.valorItens(), pedido.conteudo(), funcionarioId) == 0) {
            throw new IllegalArgumentException(JA_SAIU);
        }
    }

    /** Cancelada antes de virar venda: com a senha do gerente ligada, quem nao e administrador precisa dela. */
    @Transactional
    public void descartar(int id, Integer autorizacaoId, int funcionarioId, boolean administrador) {
        if (!administrador && autorizacaoService.buscarConfiguracao().pede(Autorizacao.Acao.DESCARTAR_VENDA)) {
            autorizacaoService.usar(autorizacaoId, Autorizacao.Acao.DESCARTAR_VENDA, funcionarioId, null, null, id, null);
        }
        concluir(id);
    }

    /** Descartada pela lista ou finalizada como venda. */
    public void concluir(int id) {
        if (esperaRepository.excluir(id) == 0) {
            throw new IllegalArgumentException(JA_SAIU);
        }
    }

    private record Resumo(String identificacao, BigDecimal unidades, BigDecimal valorItens) {
    }

    private Resumo conferir(VendaEspera.Pedido pedido) {
        List<VendaEspera.Item> itens = pedido.conteudo() == null ? null : pedido.conteudo().itens();
        if (itens == null || itens.isEmpty()) {
            throw new IllegalArgumentException("Coloque ao menos um item para guardar o pedido de venda.");
        }
        if (itens.size() > MAXIMO_ITENS) {
            throw new IllegalArgumentException("O pedido de venda em espera aceita até " + MAXIMO_ITENS + " itens.");
        }
        if (pedido.clienteId() != null) {
            clienteService.buscarPorId(pedido.clienteId());
        }
        BigDecimal unidades = Quantidade.ZERO;
        List<BigDecimal> subtotais = new ArrayList<>();
        for (VendaEspera.Item item : itens) {
            if (item.quantidade() == null || item.quantidade().signum() <= 0
                    || item.quantidade().compareTo(Quantidade.de(1_000_000)) > 0) {
                throw new IllegalArgumentException("Quantidade inválida para o produto: " + item.produtoId());
            }
            Produto produto = produtoRepository.buscarPorId(item.produtoId()).orElseThrow(
                    () -> new IllegalArgumentException("Produto não encontrado com id: " + item.produtoId()));
            unidades = unidades.add(item.quantidade());
            subtotais.add(Dinheiro.vezes(produto.getPrecoVigente(), item.quantidade()));
        }
        return new Resumo(TextoUtil.limitar(pedido.identificacao(), 80), unidades,
                Dinheiro.somar(subtotais, valor -> valor));
    }
}
