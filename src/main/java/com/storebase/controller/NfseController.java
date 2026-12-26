package com.storebase.controller;

import com.storebase.model.NotaManual;
import com.storebase.model.NotaServico;
import com.storebase.security.Acesso;
import com.storebase.service.NfseService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
public class NfseController {

    private static final String DA_ORDEM = Acesso.NFSE + " or " + Acesso.ORDENS_SERVICO;

    @Autowired
    private NfseService nfseService;

    public record Texto(String texto) {
    }

    @GetMapping("/nfse/configuracao")
    @PreAuthorize(DA_ORDEM + " or " + Acesso.CONFIGURACOES)
    public NotaServico.Configuracao configuracao() {
        return nfseService.configuracao();
    }

    @PutMapping("/nfse/configuracao")
    @PreAuthorize(Acesso.CONFIGURACOES)
    public ResponseEntity<Void> salvar(@RequestBody NotaServico.Configuracao configuracao) {
        nfseService.salvarConfiguracao(configuracao);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/nfse")
    @PreAuthorize(Acesso.NFSE)
    public List<NotaServico> listar(@RequestParam(required = false) LocalDate inicio,
                                    @RequestParam(required = false) LocalDate fim) {
        return nfseService.listar(inicio, fim);
    }

    @GetMapping("/nfse/pendentes")
    @PreAuthorize(Acesso.NFSE)
    public List<NotaServico.Pendente> pendentes() {
        return nfseService.pendentes();
    }

    @PostMapping("/nfse/manual")
    @PreAuthorize(Acesso.NFSE)
    public ResponseEntity<List<NotaServico>> manual(@RequestBody NotaManual.Servicos pedido, Authentication usuario) {
        return ResponseEntity.status(201)
                .body(nfseService.emitirManual(pedido, Integer.parseInt(usuario.getName())));
    }

    @GetMapping("/ordens-servico/{id}/nfse")
    @PreAuthorize(DA_ORDEM)
    public List<NotaServico> daOrdem(@PathVariable int id) {
        return nfseService.daOrdem(id);
    }

    @PostMapping("/ordens-servico/{id}/nfse")
    @PreAuthorize(DA_ORDEM)
    public ResponseEntity<List<NotaServico>> emitir(@PathVariable int id, Authentication usuario) {
        return ResponseEntity.status(201).body(nfseService.emitir(id, Integer.parseInt(usuario.getName())));
    }

    @GetMapping("/nfse/{id}/xml")
    @PreAuthorize(DA_ORDEM)
    public ResponseEntity<String> xml(@PathVariable int id) {
        NotaServico nota = nfseService.buscar(id);
        return NfeController.arquivo(nota.xml(), nota.chave() + "-nfse-simulada.xml");
    }

    @PostMapping("/nfse/{id}/cancelar")
    @PreAuthorize(Acesso.NFSE)
    public ResponseEntity<Void> cancelar(@PathVariable int id, @RequestBody Texto pedido, Authentication usuario) {
        nfseService.cancelar(id, pedido.texto(), Integer.parseInt(usuario.getName()));
        return ResponseEntity.noContent().build();
    }
}
