package com.storebase.controller;

import com.storebase.model.Cartao;
import com.storebase.security.Acesso;
import com.storebase.service.MaquininhaService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/maquininhas")
@PreAuthorize(Acesso.MAQUININHAS)
public class MaquininhaController {

    @Autowired
    private MaquininhaService service;

    public record Imagem(String imagem) {
    }

    @GetMapping
    public List<Cartao.Operadora> operadoras() {
        return service.operadoras();
    }

    /** O que a venda precisa para escolher a maquininha e mostrar a bandeira. */
    @GetMapping("/opcoes")
    @PreAuthorize(Acesso.TODOS)
    public Cartao.Opcoes opcoes() {
        return service.opcoes();
    }

    @GetMapping("/venda/{vendaId}")
    @PreAuthorize(Acesso.VENDAS_OU_MAQUININHAS)
    public List<Cartao.Recebivel> daVenda(@PathVariable int vendaId) {
        return service.daVenda(vendaId);
    }

    @PostMapping
    public ResponseEntity<Map<String, Integer>> cadastrar(@RequestBody Cartao.Operadora operadora) {
        return ResponseEntity.status(201).body(Map.of("id", service.cadastrar(operadora)));
    }

    @PutMapping("/{id}")
    public ResponseEntity<Void> atualizar(@PathVariable int id, @RequestBody Cartao.Operadora operadora) {
        service.atualizar(id, operadora);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/recebiveis")
    public List<Cartao.Recebivel> recebiveis(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataInicio,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataFim) {
        return service.recebiveis(dataInicio, dataFim);
    }

    @PostMapping("/recebiveis/receber")
    public ResponseEntity<Void> receber(@RequestBody Cartao.Recebimento pedido, Authentication auth) {
        service.receber(pedido, Integer.parseInt(auth.getName()));
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/recebiveis/{id}/desfazer")
    public ResponseEntity<Void> desfazer(@PathVariable long id) {
        service.desfazerRecebimento(id);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/bandeiras/{bandeira}")
    public ResponseEntity<Void> imagem(@PathVariable String bandeira, @RequestBody Imagem imagem) {
        service.salvarImagem(bandeira, imagem.imagem());
        return ResponseEntity.noContent().build();
    }
}
