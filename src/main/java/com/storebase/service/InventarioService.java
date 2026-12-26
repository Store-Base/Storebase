package com.storebase.service;

import com.storebase.util.Qtd;
import com.storebase.util.Quantidade;
import java.math.BigDecimal;
import com.storebase.model.OrigemEstoque;
import com.storebase.model.Produto;
import com.storebase.repository.InventarioRepository;
import com.storebase.repository.InventarioRepository.Inventario;
import com.storebase.repository.InventarioRepository.Status;
import com.storebase.repository.ProdutoRepository;
import com.storebase.util.TextoUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Contagem fisica do estoque. Cada item guarda o que o sistema tinha quando foi contado; ao aplicar, entra so essa
 * diferenca, e o que foi vendido depois continua valendo.
 */
@Service
public class InventarioService {

    @Autowired
    private InventarioRepository inventarioRepository;

    @Autowired
    private ProdutoRepository produtoRepository;

    @Autowired
    private ProdutoService produtoService;

    @Autowired
    private CategoriaService categoriaService;

    @Autowired
    private PerdaService perdaService;

    public record Abertura(String categoria, String observacao) {
    }

    public record Contagem(Integer produtoId, @Qtd BigDecimal quantidade, boolean somar) {
    }

    public record Detalhe(Inventario inventario, List<InventarioRepository.Item> itens,
                          List<InventarioRepository.Faltante> naoContados) {
    }

    public List<Inventario> listar() {
        return inventarioRepository.listar();
    }

    public Detalhe detalhar(int id) {
        Inventario inventario = buscar(id);
        return new Detalhe(inventario, inventarioRepository.listarItens(id), inventario.status() == Status.ABERTO
                ? inventarioRepository.listarNaoContados(id, inventario.categoria())
                : List.of());
    }

    @Transactional
    public int abrir(Abertura abertura, int funcionarioId) {
        if (inventarioRepository.listar().stream().anyMatch(i -> i.status() == Status.ABERTO)) {
            throw new IllegalArgumentException("Já há um inventário aberto nesta empresa. Aplique ou cancele antes.");
        }
        return inventarioRepository.abrir(categoriaService.conferirNome(abertura.categoria()),
                TextoUtil.limitar(abertura.observacao(), 255), funcionarioId);
    }

    @Transactional
    public void contar(int id, Contagem contagem) {
        Inventario inventario = buscarAberto(id);
        if (contagem.produtoId() == null || contagem.quantidade() == null || contagem.quantidade().signum() < 0
                || contagem.quantidade().compareTo(Quantidade.de(1_000_000)) > 0
                || (contagem.somar() && contagem.quantidade().signum() == 0)) {
            throw new IllegalArgumentException("Informe o produto e a quantidade contada.");
        }
        Produto produto = produtoService.buscarAtivoPorId(contagem.produtoId());
        if (produto.isKit()) {
            throw new IllegalArgumentException(produto.getNome()
                    + " é um kit: conte os produtos que o formam, separados.");
        }
        if (inventario.categoria() != null && !inventario.categoria().equals(produto.getCategoria())) {
            throw new IllegalArgumentException(produto.getNome() + " não é da categoria " + inventario.categoria()
                    + ", que é a deste inventário.");
        }
        inventarioRepository.contar(id, produto.getId(), contagem.quantidade(), contagem.somar(),
                produtoRepository.travarEstoque(produto.getId()));
    }

    @Transactional
    public void remover(int id, int produtoId) {
        buscarAberto(id);
        inventarioRepository.remover(id, produtoId);
    }

    /** Devolve quantos produtos tiveram o estoque ajustado. Os que nao foram contados ficam como estao. */
    @Transactional
    public int aplicar(int id, int funcionarioId) {
        buscarAberto(id);
        List<InventarioRepository.Item> itens = inventarioRepository.listarItens(id);
        if (itens.isEmpty()) {
            throw new IllegalArgumentException("Conte ao menos um produto antes de aplicar.");
        }
        int ajustados = 0;
        // Sempre na ordem do id, como na transferencia, para duas operacoes nao travarem uma a outra.
        for (InventarioRepository.Item item : itens.stream()
                .sorted(java.util.Comparator.comparingInt(InventarioRepository.Item::produtoId)).toList()) {
            BigDecimal diferenca = item.contado().subtract(item.sistema());
            if (diferenca.signum() == 0) {
                continue;
            }
            if (produtoRepository.movimentarEstoque(item.produtoId(), diferenca,
                    OrigemEstoque.de(OrigemEstoque.Tipo.AJUSTE, "Inventário nº " + id)) == 0) {
                throw new IllegalArgumentException("O estoque de " + item.nome()
                        + " ficaria negativo. Conte esse produto de novo.");
            }
            if (diferenca.signum() < 0) {
                perdaService.registrarDoInventario(id, item.produtoId(), diferenca.negate(), funcionarioId);
            }
            ajustados++;
        }
        inventarioRepository.encerrar(id, Status.APLICADO, funcionarioId);
        return ajustados;
    }

    @Transactional
    public void cancelar(int id, int funcionarioId) {
        buscarAberto(id);
        inventarioRepository.encerrar(id, Status.CANCELADO, funcionarioId);
    }

    private Inventario buscar(int id) {
        return inventarioRepository.buscar(id)
                .orElseThrow(() -> new IllegalArgumentException("Inventário não encontrado com id: " + id));
    }

    /** Travado ate o fim da transacao. */
    private Inventario buscarAberto(int id) {
        inventarioRepository.travar(id);
        Inventario inventario = buscar(id);
        if (inventario.status() != Status.ABERTO) {
            throw new IllegalArgumentException("Este inventário já foi encerrado.");
        }
        return inventario;
    }
}
