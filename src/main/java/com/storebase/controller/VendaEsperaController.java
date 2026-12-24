package com.storebase.controller;

import com.storebase.model.VendaEspera;
import com.storebase.security.Acesso;
import com.storebase.service.VendaEsperaService;
import com.storebase.util.UsuarioAtual;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/** Guardar e de quem vende; ver, retomar e descartar pede tambem a tela das nao finalizadas. */
@RestController
@RequestMapping("/vendas/espera")
@PreAuthorize(Acesso.VENDER)
public class VendaEsperaController {

    @Autowired
    private VendaEsperaService esperaService;

    @GetMapping
    @PreAuthorize(Acesso.VENDAS_ESPERA)
    public List<VendaEspera> listar() {
        return esperaService.listar();
    }

    @GetMapping("/{id}")
    @PreAuthorize(Acesso.VENDAS_ESPERA)
    public VendaEspera buscar(@PathVariable int id) {
        return esperaService.buscar(id);
    }

    @Operation(summary = "Guarda o carrinho sem vender: nao baixa estoque nem gera conta")
    @PostMapping
    public ResponseEntity<Map<String, Integer>> guardar(@RequestBody VendaEspera.Pedido pedido,
                                                        Authentication usuario) {
        int id = esperaService.guardar(pedido, Integer.parseInt(usuario.getName()));
        return ResponseEntity.status(201).body(Map.of("id", id));
    }

    @PutMapping("/{id}")
    public ResponseEntity<Void> atualizar(@PathVariable int id, @RequestBody VendaEspera.Pedido pedido,
                                          Authentication usuario) {
        esperaService.atualizar(id, pedido, Integer.parseInt(usuario.getName()));
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{id}")
    @PreAuthorize(Acesso.VENDAS_ESPERA)
    public ResponseEntity<Void> descartar(@PathVariable int id,
                                          @RequestParam(required = false) Integer autorizacaoId,
                                          Authentication usuario) {
        esperaService.descartar(id, autorizacaoId, Integer.parseInt(usuario.getName()), UsuarioAtual.ehAdministrador(usuario));
        return ResponseEntity.noContent().build();
    }
}
