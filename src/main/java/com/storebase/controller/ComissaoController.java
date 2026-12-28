package com.storebase.controller;

import com.storebase.model.Comissao;
import com.storebase.security.Acesso;
import com.storebase.service.ComissaoService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/comissoes")
@PreAuthorize(Acesso.COMISSOES)
public class ComissaoController {

    @Autowired
    private ComissaoService service;

    @GetMapping
    public List<Comissao> listar(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate de,
                                 @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate ate) {
        return service.listar(de, ate);
    }

    @PostMapping("/pagar")
    public Map<String, Integer> pagar(@RequestBody Comissao.Pagamento pagamento, Authentication usuario) {
        return Map.of("contas", service.pagar(pagamento, Integer.parseInt(usuario.getName())));
    }

    @PostMapping("/{id}/cancelar")
    public ResponseEntity<Void> cancelar(@PathVariable int id, @RequestBody Comissao.Cancelamento cancelamento) {
        service.cancelar(id, cancelamento.motivo());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/regras")
    public Comissao.Regras regras() {
        return service.regras();
    }

    @PutMapping("/regras")
    public ResponseEntity<Void> salvar(@RequestBody Comissao.Regras regras) {
        service.salvarRegras(regras);
        return ResponseEntity.noContent().build();
    }
}
