package com.storebase.controller;

import com.storebase.model.OrdemServico;
import com.storebase.security.Acesso;
import com.storebase.service.OrdemServicoService;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/ordens-servico")
@PreAuthorize(Acesso.ORDENS_SERVICO)
public class OrdemServicoController {

    @Autowired
    private OrdemServicoService ordemService;

    @GetMapping
    public List<OrdemServico> listar() {
        return ordemService.listar();
    }

    @GetMapping("/tecnicos")
    public List<OrdemServico.Tecnico> listarTecnicos() {
        return ordemService.listarTecnicos();
    }

    @GetMapping("/{id}")
    public OrdemServico buscar(@PathVariable int id) {
        return ordemService.buscar(id);
    }

    @GetMapping("/{id}/historico")
    public List<OrdemServico.Historico> historico(@PathVariable int id) {
        return ordemService.historico(id);
    }

    @PostMapping("/{id}/aprovacao")
    public ResponseEntity<Void> responder(@PathVariable int id, @RequestBody OrdemServico.Resposta resposta,
                                          Authentication usuario) {
        ordemService.responder(id, resposta, Integer.parseInt(usuario.getName()));
        return ResponseEntity.noContent().build();
    }

    @PostMapping
    public ResponseEntity<Map<String, Integer>> abrir(@RequestBody OrdemServico.Entrada ordem, Authentication usuario) {
        return ResponseEntity.status(201)
                .body(Map.of("id", ordemService.abrir(ordem, Integer.parseInt(usuario.getName()))));
    }

    @PutMapping("/{id}")
    public ResponseEntity<Void> atualizar(@PathVariable int id, @RequestBody OrdemServico.Entrada ordem,
                                          Authentication usuario) {
        ordemService.atualizar(id, ordem, Integer.parseInt(usuario.getName()));
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<Void> mudarStatus(@PathVariable int id,
                                            @RequestParam OrdemServico.Status status, Authentication usuario) {
        ordemService.mudarStatus(id, status, Integer.parseInt(usuario.getName()));
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{id}/etapa")
    public ResponseEntity<Void> mudarEtapa(@PathVariable int id, @RequestParam int etapaId, Authentication usuario) {
        ordemService.mudarEtapa(id, etapaId, Integer.parseInt(usuario.getName()));
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Entrega a ordem e cobra o cliente",
            description = "As pecas viram um pedido de venda e a mao de obra, uma conta a receber.")
    @PostMapping("/{id}/entrega")
    @PreAuthorize(Acesso.ENTREGAR_ORDEM)
    public OrdemServico entregar(@PathVariable int id, @RequestBody OrdemServico.Entrega entrega,
                                 Authentication usuario) {
        return ordemService.entregar(id, entrega, Integer.parseInt(usuario.getName()));
    }
}
