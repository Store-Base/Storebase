package com.storebase.controller;

import com.storebase.model.EntradaEstoque;
import com.storebase.model.HistoricoPreco;
import com.storebase.model.Pagina;
import com.storebase.model.Produto;
import com.storebase.repository.HistoricoPrecoRepository;
import com.storebase.service.ProdutoService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/produtos")
@PreAuthorize("hasAnyRole('ADMINISTRADOR','GERENTE_ESTOQUE')")
public class ProdutoController {

    // O vendedor consulta produtos na venda e no orcamento, mas nao altera.
    private static final String LEITURA = "hasAnyRole('ADMINISTRADOR','GERENTE_ESTOQUE','VENDEDOR')";

    @Autowired
    private ProdutoService produtoService;

    @Autowired
    private HistoricoPrecoRepository historicoPrecoRepository;

    @GetMapping
    @PreAuthorize(LEITURA)
    public List<Produto> listarTodos() {
        return produtoService.listarTodos();
    }

    /** Com page a resposta vem paginada; sem ele, a lista inteira (D14). */
    @GetMapping(params = "page")
    @PreAuthorize(LEITURA)
    public Pagina<Produto> listarPagina(@RequestParam(defaultValue = "0") int page,
                                        @RequestParam(defaultValue = "10") int size,
                                        @RequestParam(defaultValue = "") String search) {
        return produtoService.listarPagina(true, page, size, search);
    }

    @GetMapping("/{id}")
    @PreAuthorize(LEITURA)
    public ResponseEntity<Produto> buscarPorId(@PathVariable int id) {
        return ResponseEntity.ok(produtoService.buscarPorId(id));
    }

    @GetMapping("/buscar")
    @PreAuthorize(LEITURA)
    public List<Produto> buscarPorNome(@RequestParam String nome) {
        return produtoService.buscarPorNome(nome);
    }

    @GetMapping("/codigo/{codigo}")
    public ResponseEntity<Produto> buscarPorCodigo(@PathVariable String codigo) {
        return produtoService.buscarPorCodigo(codigo)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/codigo-barras/{codigo}")
    @PreAuthorize(LEITURA)
    public ResponseEntity<Produto> buscarPorCodigoBarras(@PathVariable String codigo) {
        return produtoService.buscarPorCodigoBarras(codigo)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping
    public ResponseEntity<Void> cadastrar(@RequestBody Produto produto) {
        produtoService.cadastrar(produto);
        return ResponseEntity.status(201).build();
    }

    @PutMapping("/{id}")
    public ResponseEntity<Void> atualizar(@PathVariable int id, @RequestBody Produto produto) {
        produto.setId(id);
        produtoService.atualizar(produto);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deletar(@PathVariable int id) {
        produtoService.deletar(id);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{id}/reativar")
    public ResponseEntity<Void> reativar(@PathVariable int id) {
        produtoService.reativar(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/inativos")
    public List<Produto> listarInativos() {
        return produtoService.listarInativos();
    }

    @GetMapping(value = "/inativos", params = "page")
    public Pagina<Produto> listarPaginaInativos(@RequestParam(defaultValue = "0") int page,
                                                @RequestParam(defaultValue = "10") int size,
                                                @RequestParam(defaultValue = "") String search) {
        return produtoService.listarPagina(false, page, size, search);
    }

    @PatchMapping("/{id}/estoque")
    public ResponseEntity<Void> registrarEntrada(@PathVariable int id, @RequestBody EntradaEstoque entrada) {
        produtoService.registrarEntrada(id, entrada.getQuantidade(), entrada.getMotivo());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/estoque-baixo")
    public List<Produto> listarEstoqueBaixo(@RequestParam(required = false) Integer limite) {
        return produtoService.listarEstoqueBaixo(limite);
    }

    @GetMapping("/{id}/historico-preco")
    public List<HistoricoPreco> historicoPreco(@PathVariable int id) {
        return historicoPrecoRepository.listarPorProduto(id);
    }
}
