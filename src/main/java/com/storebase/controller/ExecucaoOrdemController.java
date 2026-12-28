package com.storebase.controller;

import com.storebase.model.PecaOrdem;
import com.storebase.model.TempoOrdem;
import com.storebase.security.Acesso;
import com.storebase.service.PecaOrdemService;
import com.storebase.service.TempoOrdemService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/** O que acontece enquanto a ordem e feita: o tempo de servico e a peca que falta. */
@RestController
@RequestMapping("/ordens-servico/{ordemId}")
@PreAuthorize(Acesso.ORDENS_SERVICO)
public class ExecucaoOrdemController {

    @Autowired
    private TempoOrdemService tempoService;

    @Autowired
    private PecaOrdemService pecaService;

    @GetMapping("/tempo")
    public TempoOrdem tempo(@PathVariable int ordemId, Authentication usuario) {
        return tempoService.consultar(ordemId, Integer.parseInt(usuario.getName()));
    }

    @PostMapping("/tempo/iniciar")
    public ResponseEntity<Void> iniciar(@PathVariable int ordemId, Authentication usuario) {
        tempoService.iniciar(ordemId, Integer.parseInt(usuario.getName()));
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/tempo/pausar")
    public ResponseEntity<Void> pausar(@PathVariable int ordemId, @RequestBody TempoOrdem.Pausa pausa,
                                       Authentication usuario) {
        tempoService.pausar(ordemId, pausa, Integer.parseInt(usuario.getName()));
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/tempo/terminar")
    public ResponseEntity<Void> terminar(@PathVariable int ordemId, Authentication usuario) {
        tempoService.terminar(ordemId, Integer.parseInt(usuario.getName()));
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/tempo/{id}")
    public ResponseEntity<Void> excluirTempo(@PathVariable int ordemId, @PathVariable int id,
                                             Authentication usuario) {
        tempoService.excluir(ordemId, id, Integer.parseInt(usuario.getName()));
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/tempo/cobrar")
    public ResponseEntity<Void> cobrarTempo(@PathVariable int ordemId, Authentication usuario) {
        tempoService.cobrar(ordemId, Integer.parseInt(usuario.getName()));
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/pecas-em-falta")
    public PecaOrdem pecas(@PathVariable int ordemId) {
        return pecaService.consultar(ordemId);
    }

    @PostMapping("/pecas-em-falta")
    @PreAuthorize(Acesso.PEDIR_PECA)
    public ResponseEntity<Map<String, Integer>> pedir(@PathVariable int ordemId, @RequestBody PecaOrdem.Pedir pedido,
                                                      Authentication usuario) {
        return ResponseEntity.status(201).body(Map.of("pedidoCompraId",
                pecaService.pedir(ordemId, pedido, Integer.parseInt(usuario.getName()))));
    }
}
