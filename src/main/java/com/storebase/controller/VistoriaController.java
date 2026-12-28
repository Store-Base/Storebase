package com.storebase.controller;

import com.storebase.model.Vistoria;
import com.storebase.security.Acesso;
import com.storebase.service.VistoriaService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/ordens-servico/{ordemId}/vistorias")
@PreAuthorize(Acesso.ORDENS_SERVICO)
public class VistoriaController {

    @Autowired
    private VistoriaService service;

    @GetMapping
    public List<Vistoria> listar(@PathVariable int ordemId) {
        return service.daOrdem(ordemId);
    }

    @PostMapping
    public ResponseEntity<Map<String, Integer>> criar(@PathVariable int ordemId,
                                                      @RequestBody Vistoria.Entrada vistoria, Authentication usuario) {
        return ResponseEntity.status(201)
                .body(Map.of("id", service.criar(ordemId, vistoria, Integer.parseInt(usuario.getName()))));
    }

    @PutMapping("/{id}")
    public ResponseEntity<Void> atualizar(@PathVariable int ordemId, @PathVariable int id,
                                          @RequestBody Vistoria.Entrada vistoria) {
        service.atualizar(ordemId, id, vistoria);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/fotos")
    public ResponseEntity<Void> incluirFoto(@PathVariable int ordemId, @PathVariable int id,
                                            @RequestBody Vistoria.NovaFoto foto) {
        service.incluirFoto(ordemId, id, foto);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{id}/fotos/{fotoId}")
    public ResponseEntity<Void> removerFoto(@PathVariable int ordemId, @PathVariable int id, @PathVariable int fotoId) {
        service.removerFoto(ordemId, id, fotoId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/assinatura")
    public ResponseEntity<Void> assinar(@PathVariable int ordemId, @PathVariable int id,
                                        @RequestBody Vistoria.Assinatura assinatura, Authentication usuario) {
        service.assinar(ordemId, id, assinatura, Integer.parseInt(usuario.getName()));
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> excluir(@PathVariable int ordemId, @PathVariable int id, Authentication usuario) {
        service.excluir(ordemId, id, Integer.parseInt(usuario.getName()));
        return ResponseEntity.noContent().build();
    }
}
