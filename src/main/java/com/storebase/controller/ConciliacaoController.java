package com.storebase.controller;

import com.storebase.model.Banco;
import com.storebase.security.Acesso;
import com.storebase.service.ConciliacaoService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/conciliacao")
@PreAuthorize(Acesso.CONCILIACAO)
public class ConciliacaoController {

    @Autowired
    private ConciliacaoService service;

    /** @param arquivo o OFX em base64 */
    public record Arquivo(String arquivo) {
    }

    public record Escolha(List<Long> movimentos, List<Long> recebiveis) {
    }

    public record Novo(String descricao, Integer planoContaId) {
    }

    @GetMapping("/{contaId}")
    public Banco.Conciliacao conferir(@PathVariable int contaId) {
        return service.conferir(contaId);
    }

    @PostMapping("/{contaId}/ofx")
    public Banco.Importado importar(@PathVariable int contaId, @RequestBody Arquivo arquivo) {
        return service.importar(contaId, arquivo.arquivo());
    }

    @PostMapping("/{contaId}/automaticos")
    public Map<String, Integer> automaticos(@PathVariable int contaId, Authentication auth) {
        return Map.of("conciliados", service.conciliarAutomaticos(contaId, Integer.parseInt(auth.getName())));
    }

    @PostMapping("/itens/{id}/conciliar")
    public ResponseEntity<Void> conciliar(@PathVariable long id, @RequestBody Escolha escolha, Authentication auth) {
        service.conciliar(id, escolha.movimentos(), escolha.recebiveis(), Integer.parseInt(auth.getName()));
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/itens/{id}/lancar")
    public ResponseEntity<Void> lancar(@PathVariable long id, @RequestBody Novo novo, Authentication auth) {
        service.lancar(id, novo.descricao(), novo.planoContaId(), Integer.parseInt(auth.getName()));
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/itens/{id}/ignorar")
    public ResponseEntity<Void> ignorar(@PathVariable long id) {
        service.ignorar(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/itens/{id}/desfazer")
    public ResponseEntity<Void> desfazer(@PathVariable long id) {
        service.desfazer(id);
        return ResponseEntity.noContent().build();
    }
}
