package com.storebase.controller;

import com.storebase.model.FavoritoRelatorio;
import com.storebase.repository.FavoritoRepository;
import com.storebase.security.Acesso;
import com.storebase.util.TextoUtil;
import com.storebase.util.UsuarioAtual;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Relatorios favoritos. Sao de cada pessoa e nao dao acesso a nada: o relatorio aberto por um favorito continua
 * exigindo a tela dele.
 */
@RestController
@RequestMapping("/favoritos")
@PreAuthorize(Acesso.TODOS)
public class FavoritoController {

    private static final int TAMANHO_DOS_FILTROS = 2000;

    @Autowired
    private FavoritoRepository repository;

    @Autowired
    private ObjectMapper objectMapper;

    @GetMapping
    public List<FavoritoRelatorio> listar() {
        return repository.listar(UsuarioAtual.id());
    }

    @PostMapping
    public ResponseEntity<Map<String, Integer>> cadastrar(@RequestBody FavoritoRelatorio favorito) {
        String tela = favorito.tela();
        if (tela == null || tela.length() > 60 || !tela.matches("/(dre|quadro|relatorios/[a-z-]+)")) {
            throw new IllegalArgumentException("Relatório inválido.");
        }
        int id = semRepetir(() -> repository.inserir(UsuarioAtual.id(), tela, nome(favorito), filtros(favorito)));
        return ResponseEntity.status(201).body(Map.of("id", id));
    }

    @PutMapping("/{id}")
    public ResponseEntity<Void> atualizar(@PathVariable int id, @RequestBody FavoritoRelatorio favorito) {
        boolean achou = semRepetir(() -> repository.atualizar(UsuarioAtual.id(), id, nome(favorito),
                filtros(favorito)));
        if (!achou) {
            throw new IllegalArgumentException("Favorito não encontrado.");
        }
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> excluir(@PathVariable int id) {
        repository.excluir(UsuarioAtual.id(), id);
        return ResponseEntity.noContent().build();
    }

    private static String nome(FavoritoRelatorio favorito) {
        String nome = TextoUtil.limitar(favorito.nome(), 60);
        if (nome == null) {
            throw new IllegalArgumentException("Dê um nome ao favorito.");
        }
        return nome;
    }

    private String filtros(FavoritoRelatorio favorito) {
        String filtros = objectMapper.writeValueAsString(favorito.filtros() == null ? Map.of() : favorito.filtros());
        if (filtros.length() > TAMANHO_DOS_FILTROS) {
            throw new IllegalArgumentException("Os filtros deste favorito são grandes demais.");
        }
        return filtros;
    }

    private static <T> T semRepetir(Supplier<T> gravar) {
        try {
            return gravar.get();
        } catch (DuplicateKeyException e) {
            throw new IllegalArgumentException("Você já tem um favorito com esse nome.");
        }
    }
}
