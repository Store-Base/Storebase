package com.storebase.controller;

import com.storebase.model.EntradaEstoque;
import com.storebase.model.HistoricoPreco;
import com.storebase.model.Pagina;
import com.storebase.model.Produto;
import com.storebase.repository.HistoricoPrecoRepository;
import com.storebase.security.Acesso;
import com.storebase.service.ProdutoFotoService;
import com.storebase.service.ProdutoService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.List;

@RestController
@RequestMapping("/produtos")
@PreAuthorize(Acesso.PRODUTOS)
public class ProdutoController {

    @Autowired
    private ProdutoFotoService fotoService;

    /** @param imagem PNG ou JPEG em data URL; nula, sem foto */
    public record Foto(String imagem) {
    }

    @GetMapping("/{id}/foto")
    @PreAuthorize(Acesso.LER_PRODUTOS)
    public Foto buscarFoto(@PathVariable int id) {
        return new Foto(fotoService.buscar(id));
    }

    @PutMapping("/{id}/foto")
    @PreAuthorize(Acesso.PRODUTOS)
    public ResponseEntity<Void> salvarFoto(@PathVariable int id, @RequestBody Foto foto) {
        fotoService.salvar(id, foto.imagem());
        return ResponseEntity.noContent().build();
    }

    @Autowired
    private ProdutoService produtoService;

    @Autowired
    private HistoricoPrecoRepository historicoPrecoRepository;

    @GetMapping
    @PreAuthorize(Acesso.LER_PRODUTOS)
    public List<Produto> listarTodos() {
        return produtoService.listarTodos();
    }

    /** Com page a resposta vem paginada; sem ele, a lista inteira (D14). */
    @GetMapping(params = "page")
    @PreAuthorize(Acesso.LER_PRODUTOS)
    public Pagina<Produto> listarPagina(@RequestParam(defaultValue = "0") int page,
                                        @RequestParam(defaultValue = "10") int size,
                                        @RequestParam(defaultValue = "") String search) {
        return produtoService.listarPagina(true, page, size, search);
    }

    @GetMapping("/{id}")
    @PreAuthorize(Acesso.LER_PRODUTOS)
    public ResponseEntity<Produto> buscarPorId(@PathVariable int id) {
        return ResponseEntity.ok(produtoService.buscarPorId(id));
    }

    @GetMapping("/buscar")
    @PreAuthorize(Acesso.LER_PRODUTOS)
    public List<Produto> buscarPorNome(@RequestParam String nome) {
        return produtoService.buscarPorNome(nome);
    }

    @GetMapping("/codigo/{codigo}")
    @PreAuthorize(Acesso.LER_PRODUTOS)
    public ResponseEntity<Produto> buscarPorCodigo(@PathVariable String codigo) {
        return produtoService.buscarPorCodigo(codigo)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/codigo-barras/{codigo}")
    @PreAuthorize(Acesso.LER_PRODUTOS)
    public ResponseEntity<Produto> buscarPorCodigoBarras(@PathVariable String codigo) {
        return produtoService.buscarPorCodigoBarras(codigo)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping
    public ResponseEntity<Map<String, Integer>> cadastrar(@RequestBody Produto produto) {
        // Kit e variacao tem rotas proprias.
        produto.setKit(false);
        produto.setModeloId(null);
        produto.setNomeModelo(null);
        produto.setTamanho(null);
        produto.setCor(null);
        produtoService.cadastrar(produto);
        // O numero do produto, para a tela gravar a foto dele em seguida.
        return ResponseEntity.status(201).body(Map.of("id", produto.getId()));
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
    @PreAuthorize(Acesso.LER_ESTOQUE_BAIXO)
    public ResponseEntity<Void> registrarEntrada(@PathVariable int id, @RequestBody EntradaEstoque entrada) {
        produtoService.registrarEntrada(id, entrada.getQuantidade(), entrada.getMotivo());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/estoque-baixo")
    @PreAuthorize(Acesso.LER_ESTOQUE_BAIXO)
    public List<Produto> listarEstoqueBaixo(@RequestParam(required = false) Integer limite) {
        return produtoService.listarEstoqueBaixo(limite);
    }

    @GetMapping("/{id}/historico-preco")
    public List<HistoricoPreco> historicoPreco(@PathVariable int id) {
        return historicoPrecoRepository.listarPorProduto(id);
    }
}
