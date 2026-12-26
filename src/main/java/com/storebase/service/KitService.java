package com.storebase.service;

import com.storebase.util.Qtd;
import com.storebase.util.Quantidade;
import com.storebase.model.Produto;
import com.storebase.repository.KitRepository;
import com.storebase.repository.ProdutoRepository;
import com.storebase.util.Dinheiro;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Kit ou combo: um produto vendido com preco proprio que, na venda, baixa o estoque de cada componente. O estoque dele
 * e quantos da para montar, e o custo e a soma dos componentes.
 */
@Service
public class KitService {

    @Autowired
    private KitRepository kitRepository;

    @Autowired
    private ProdutoRepository produtoRepository;

    @Autowired
    private ProdutoService produtoService;

    public record Item(Integer produtoId, @Qtd BigDecimal quantidade) {
    }

    public record Pedido(String nome, String codigo, BigDecimal precoVenda, String categoria, String codigoBarras,
                         List<Item> componentes) {
    }

    public record Kit(Produto produto, List<KitRepository.Componente> componentes) {
    }

    public List<Kit> listar() {
        return kitRepository.listarIds().stream()
                .map(id -> new Kit(produtoService.buscarPorId(id), kitRepository.listarComponentes(id))).toList();
    }

    @Transactional
    public int cadastrar(Pedido pedido) {
        validarNome(pedido);
        List<Map.Entry<Integer, BigDecimal>> componentes = new ArrayList<>();
        BigDecimal custo = conferir(pedido.componentes(), componentes);
        Produto kit = new Produto(pedido.nome().trim(), pedido.codigo(), pedido.precoVenda(), custo,
                pedido.categoria(), Quantidade.ZERO);
        kit.setCodigoBarras(pedido.codigoBarras());
        kit.setEstoqueMinimo(Quantidade.ZERO);
        kit.setKit(true);
        produtoService.cadastrar(kit);
        kitRepository.substituirComponentes(kit.getId(), componentes);
        return kit.getId();
    }

    @Transactional
    public void atualizar(int id, Pedido pedido) {
        validarNome(pedido);
        Produto kit = produtoService.buscarPorId(id);
        if (!kit.isKit()) {
            throw new IllegalArgumentException(kit.getNome() + " não é um kit.");
        }
        List<Map.Entry<Integer, BigDecimal>> componentes = new ArrayList<>();
        BigDecimal custo = conferir(pedido.componentes(), componentes);
        kit.setNome(pedido.nome().trim());
        kit.setCodigo(pedido.codigo());
        kit.setPrecoVenda(pedido.precoVenda());
        kit.setCategoria(pedido.categoria());
        kit.setCodigoBarras(pedido.codigoBarras() == null ? "" : pedido.codigoBarras());
        // A referencia nova nao pode ser de outro produto.
        produtoRepository.buscarPorCodigo(kit.getCodigo()).filter(outro -> outro.getId() != id).ifPresent(outro -> {
            throw new IllegalArgumentException("A referência " + outro.getCodigo() + " já é do produto "
                    + outro.getNome() + ".");
        });
        produtoService.atualizar(kit);
        kitRepository.substituirComponentes(id, componentes);
        produtoService.atualizarCusto(kit, custo);
    }

    private static void validarNome(Pedido pedido) {
        if (pedido.nome() == null || pedido.nome().isBlank()) {
            throw new IllegalArgumentException("Informe o nome do kit.");
        }
    }

    /** Enche a lista com {produto, quantidade} e devolve o custo do kit. */
    private BigDecimal conferir(List<Item> itens, List<Map.Entry<Integer, BigDecimal>> componentes) {
        if (itens == null || itens.isEmpty()) {
            throw new IllegalArgumentException("Adicione ao menos um produto ao kit.");
        }
        Set<Integer> vistos = new HashSet<>();
        BigDecimal custo = Dinheiro.ZERO;
        BigDecimal unidades = Quantidade.ZERO;
        for (Item item : itens) {
            if (item.produtoId() == null || item.quantidade() == null || item.quantidade().signum() <= 0) {
                throw new IllegalArgumentException("Informe o produto e uma quantidade maior que zero em cada item.");
            }
            if (!vistos.add(item.produtoId())) {
                throw new IllegalArgumentException("Cada produto entra uma vez só no kit.");
            }
            Produto produto = produtoService.buscarAtivoPorId(item.produtoId());
            if (produto.isKit()) {
                throw new IllegalArgumentException("Um kit não pode ter outro kit dentro.");
            }
            custo = custo.add(Dinheiro.vezes(produto.getCusto(), item.quantidade()));
            unidades = unidades.add(item.quantidade());
            componentes.add(Map.entry(produto.getId(), item.quantidade()));
        }
        if (itens.size() < 2 && unidades.compareTo(Quantidade.de(2)) < 0) {
            throw new IllegalArgumentException("O kit precisa de ao menos duas unidades ou dois produtos.");
        }
        return custo;
    }
}
