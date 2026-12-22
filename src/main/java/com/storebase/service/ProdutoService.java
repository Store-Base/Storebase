package com.storebase.service;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.storebase.model.Pagina;
import com.storebase.model.Produto;
import com.storebase.model.SituacaoEstoque;
import com.storebase.repository.HistoricoPrecoRepository;
import com.storebase.repository.ProdutoRepository;

@Service
public class ProdutoService {

    @Autowired
    private ProdutoRepository produtoRepository;

    @Autowired
    private HistoricoPrecoRepository historicoPrecoRepository;

    public void cadastrar(Produto produto) {
        if (produto.getPrecoVenda() <= 0) {
            throw new IllegalArgumentException("Preço de venda deve ser maior que zero.");
        }
        if (produto.getCodigo() == null || produto.getCodigo().isBlank()) {
            throw new IllegalArgumentException("Código de referência do produto não pode ser vazio.");
        }
        produtoRepository.buscarPorCodigo(produto.getCodigo()).ifPresent(p -> {
            throw new IllegalArgumentException(p.isAtivo()
                    ? "Já existe um produto com o código de referência: " + produto.getCodigo()
                    : "O código de referência " + produto.getCodigo() + " é do produto inativo " + p.getNome()
                            + ". Reative esse produto ou use outro código.");
        });
        if (produto.getEstoqueMinimo() == null) {
            produto.setEstoqueMinimo(Produto.ESTOQUE_MINIMO_PADRAO);
        }
        validarEstoqueMinimo(produto);
        prepararCodigoBarras(produto);
        produtoRepository.salvar(produto);
    }

    public void atualizar(Produto produto) {
        if (produto.getPrecoVenda() <= 0) {
            throw new IllegalArgumentException("Preço de venda deve ser maior que zero.");
        }
        Produto existente = buscarPorId(produto.getId());

        // A tela antiga nao envia o estoque minimo: sem ele, vale o que ja estava gravado.
        if (produto.getEstoqueMinimo() == null) {
            produto.setEstoqueMinimo(existente.getEstoqueMinimo());
        }
        validarEstoqueMinimo(produto);
        // Ela tambem nao envia o codigo de barras. Para apagar, o campo vem vazio.
        if (produto.getCodigoBarras() == null) {
            produto.setCodigoBarras(existente.getCodigoBarras());
        }
        prepararCodigoBarras(produto);
        // Inativar e reativar tem rotas proprias; editar nao muda isso.
        produto.setAtivo(existente.isAtivo());

        if (existente.getPrecoVenda() != produto.getPrecoVenda()
                || existente.getCusto() != produto.getCusto()) {
            historicoPrecoRepository.registrar(
                produto.getId(),
                existente.getPrecoVenda(), produto.getPrecoVenda(),
                existente.getCusto(), produto.getCusto()
            );
        }

        produtoRepository.atualizar(produto);
    }

    public void deletar(int id) {
        buscarPorId(id);
        produtoRepository.deletar(id);
    }

    public void reativar(int id) {
        buscarPorId(id);
        produtoRepository.reativar(id);
    }

    public Produto buscarPorId(int id) {
        return produtoRepository.buscarPorId(id)
                .orElseThrow(() -> new IllegalArgumentException("Produto não encontrado com id: " + id));
    }

    /** Para vender, orcar ou movimentar estoque: o produto precisa estar ativo. */
    public Produto buscarAtivoPorId(int id) {
        Produto produto = buscarPorId(id);
        if (!produto.isAtivo()) {
            throw new IllegalArgumentException("Produto inativo: " + produto.getNome());
        }
        return produto;
    }

    public List<Produto> listarInativos() {
        return produtoRepository.listarInativos();
    }

    public Pagina<Produto> listarPagina(boolean ativo, int page, int size, String search) {
        return produtoRepository.listarPagina(ativo, page, size, search);
    }

    public List<Produto> listarTodos() {
        return produtoRepository.listarTodos();
    }

    public List<Produto> buscarPorNome(String nome) {
        return produtoRepository.buscarPorNome(nome);
    }

    public Optional<Produto> buscarPorCodigo(String codigo) {
        return produtoRepository.buscarPorCodigo(codigo).filter(Produto::isAtivo);
    }

    public Optional<Produto> buscarPorCodigoBarras(String codigoBarras) {
        return produtoRepository.buscarPorCodigoBarras(codigoBarras.trim()).filter(Produto::isAtivo);
    }

    /** Sem limite, vale o estoque minimo de cada produto. */
    public List<Produto> listarEstoqueBaixo(Integer limite) {
        if (limite == null) {
            return listarTodos().stream()
                    .filter(p -> p.getSituacaoEstoque() != SituacaoEstoque.OK)
                    .sorted(Comparator.comparingInt(Produto::getQuantidadeEstoque))
                    .toList();
        }
        return produtoRepository.listarEstoqueBaixo(limite);
    }

    public void registrarEntrada(int produtoId, int quantidade) {
        if (quantidade <= 0) {
            throw new IllegalArgumentException("Quantidade de entrada deve ser maior que zero.");
        }
        Produto produto = buscarAtivoPorId(produtoId);
        produto.setQuantidadeEstoque(produto.getQuantidadeEstoque() + quantidade);
        produtoRepository.atualizar(produto);
    }

    /** Vazio vira nulo, que nao entra no indice unico; preenchido, nao pode ser de outro produto. */
    private void prepararCodigoBarras(Produto produto) {
        String codigo = produto.getCodigoBarras();
        if (codigo == null || codigo.isBlank()) {
            produto.setCodigoBarras(null);
            return;
        }
        String limpo = codigo.trim();
        produto.setCodigoBarras(limpo);
        produtoRepository.buscarPorCodigoBarras(limpo)
                .filter(outro -> outro.getId() != produto.getId())
                .ifPresent(outro -> {
                    throw new IllegalArgumentException("O código de barras " + limpo + " já é do produto "
                            + (outro.isAtivo() ? "" : "inativo ") + outro.getNome() + ".");
                });
    }

    private void validarEstoqueMinimo(Produto produto) {
        if (produto.getEstoqueMinimo() < 0) {
            throw new IllegalArgumentException("Estoque mínimo não pode ser negativo.");
        }
    }
}
