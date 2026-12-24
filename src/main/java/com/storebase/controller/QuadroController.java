package com.storebase.controller;

import com.storebase.model.Agenda.Opcao;
import com.storebase.model.Agenda.Vinculo;
import com.storebase.model.Quadro.Automacoes;
import com.storebase.model.Quadro.Coluna;
import com.storebase.model.Quadro.Detalhe;
import com.storebase.model.Quadro.Entrada;
import com.storebase.model.Quadro.Movimento;
import com.storebase.model.Quadro.Tela;
import com.storebase.repository.QuadroRepository;
import com.storebase.security.Acesso;
import com.storebase.service.QuadroService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/quadro")
@PreAuthorize(Acesso.QUADRO)
public class QuadroController {

    @Autowired
    private QuadroService service;

    public record Texto(String texto) {
    }

    public record Marca(boolean feito) {
    }

    public record EtiquetaNova(String nome, String cor) {
    }

    /** @param conteudo o arquivo em Base64, que o Jackson converte */
    public record Arquivo(String nome, byte[] conteudo) {
    }

    @GetMapping
    public Tela tela() {
        return service.tela();
    }

    @GetMapping("/vinculos")
    public List<Opcao> vinculos(@RequestParam Vinculo tipo, @RequestParam(required = false) String busca) {
        return service.vinculos(tipo, busca);
    }

    @GetMapping("/cartoes/{id}")
    public Detalhe detalhe(@PathVariable int id) {
        return service.detalhe(id);
    }

    @PostMapping("/cartoes")
    public ResponseEntity<Map<String, Integer>> cadastrar(@RequestBody Entrada dados) {
        return ResponseEntity.status(201).body(Map.of("id", service.cadastrar(dados)));
    }

    @PutMapping("/cartoes/{id}")
    public ResponseEntity<Void> atualizar(@PathVariable int id, @RequestBody Entrada dados) {
        service.atualizar(id, dados);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/cartoes/{id}/posicao")
    public ResponseEntity<Void> mover(@PathVariable int id, @RequestBody Movimento movimento) {
        service.mover(id, movimento);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/cartoes/{id}")
    public ResponseEntity<Void> excluir(@PathVariable int id) {
        service.excluir(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/cartoes/{id}/itens")
    public ResponseEntity<Void> adicionarItem(@PathVariable int id, @RequestBody Texto corpo) {
        service.adicionarItem(id, corpo.texto());
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/cartoes/{id}/itens/{item}")
    public ResponseEntity<Void> marcarItem(@PathVariable int id, @PathVariable int item, @RequestBody Marca corpo) {
        service.marcarItem(id, item, corpo.feito());
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/cartoes/{id}/itens/{item}")
    public ResponseEntity<Void> excluirItem(@PathVariable int id, @PathVariable int item) {
        service.excluirItem(id, item);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/cartoes/{id}/comentarios")
    public ResponseEntity<Void> comentar(@PathVariable int id, @RequestBody Texto corpo) {
        service.comentar(id, corpo.texto());
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/cartoes/{id}/comentarios/{comentario}")
    public ResponseEntity<Void> excluirComentario(@PathVariable int id, @PathVariable int comentario) {
        service.excluirComentario(id, comentario);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/cartoes/{id}/anexos")
    public ResponseEntity<Void> anexar(@PathVariable int id, @RequestBody Arquivo arquivo) {
        service.anexar(id, arquivo.nome(), arquivo.conteudo());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/cartoes/{id}/anexos/{anexo}")
    public ResponseEntity<byte[]> baixar(@PathVariable int id, @PathVariable int anexo) {
        QuadroRepository.Arquivo arquivo = service.arquivo(id, anexo);
        // Sempre como download: um HTML anexado nunca abre dentro do sistema.
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_OCTET_STREAM)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(arquivo.nome(), StandardCharsets.UTF_8).build().toString())
                .header("X-Content-Type-Options", "nosniff")
                .body(arquivo.conteudo());
    }

    @DeleteMapping("/cartoes/{id}/anexos/{anexo}")
    public ResponseEntity<Void> excluirAnexo(@PathVariable int id, @PathVariable int anexo) {
        service.excluirAnexo(id, anexo);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/colunas")
    @PreAuthorize(Acesso.QUADRO + " and " + Acesso.ADMINISTRADOR)
    public ResponseEntity<Void> criarColuna(@RequestBody Coluna dados) {
        service.salvarColuna(null, dados);
        return ResponseEntity.status(201).build();
    }

    @PutMapping("/colunas/{id}")
    @PreAuthorize(Acesso.QUADRO + " and " + Acesso.ADMINISTRADOR)
    public ResponseEntity<Void> mudarColuna(@PathVariable int id, @RequestBody Coluna dados) {
        service.salvarColuna(id, dados);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/colunas/ordem")
    @PreAuthorize(Acesso.QUADRO + " and " + Acesso.ADMINISTRADOR)
    public ResponseEntity<Void> ordenar(@RequestBody List<Integer> ids) {
        service.ordenarColunas(ids);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/colunas/{id}")
    @PreAuthorize(Acesso.QUADRO + " and " + Acesso.ADMINISTRADOR)
    public ResponseEntity<Void> excluirColuna(@PathVariable int id) {
        service.excluirColuna(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/etiquetas")
    public ResponseEntity<Void> criarEtiqueta(@RequestBody EtiquetaNova dados) {
        service.salvarEtiqueta(null, dados.nome(), dados.cor());
        return ResponseEntity.status(201).build();
    }

    @PutMapping("/etiquetas/{id}")
    @PreAuthorize(Acesso.QUADRO + " and " + Acesso.ADMINISTRADOR)
    public ResponseEntity<Void> mudarEtiqueta(@PathVariable int id, @RequestBody EtiquetaNova dados) {
        service.salvarEtiqueta(id, dados.nome(), dados.cor());
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/etiquetas/{id}")
    @PreAuthorize(Acesso.QUADRO + " and " + Acesso.ADMINISTRADOR)
    public ResponseEntity<Void> excluirEtiqueta(@PathVariable int id) {
        service.excluirEtiqueta(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/automacoes")
    public Automacoes automacoes() {
        return service.automacoes();
    }

    @PutMapping("/automacoes")
    @PreAuthorize(Acesso.QUADRO + " and " + Acesso.ADMINISTRADOR)
    public Automacoes salvar(@RequestBody Automacoes novas) {
        service.salvarAutomacoes(novas);
        return service.automacoes();
    }
}
