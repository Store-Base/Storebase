package com.storebase.controller;

import com.storebase.model.ConfiguracaoNfce;
import com.storebase.model.Nfce;
import com.storebase.security.Acesso;
import com.storebase.service.NfceService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class NfceController {

    @Autowired
    private NfceService nfceService;

    @GetMapping("/nfce/configuracao")
    @PreAuthorize(Acesso.EMITIR_DA_VENDA + " or " + Acesso.CONFIGURACOES)
    public ConfiguracaoNfce configuracao() {
        return nfceService.configuracao();
    }

    @PutMapping("/nfce/configuracao")
    @PreAuthorize(Acesso.CONFIGURACOES)
    public ResponseEntity<Void> salvar(@RequestBody ConfiguracaoNfce configuracao) {
        nfceService.salvarConfiguracao(configuracao);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/vendas/{id}/nfce")
    @PreAuthorize(Acesso.EMITIR_DA_VENDA)
    public ResponseEntity<Nfce> emitir(@PathVariable int id, Authentication usuario) {
        return ResponseEntity.status(201).body(nfceService.emitir(id, Integer.parseInt(usuario.getName())));
    }

    /** Sem NFC-e, responde 204. */
    @GetMapping("/vendas/{id}/nfce")
    @PreAuthorize(Acesso.LER_NFE)
    public ResponseEntity<Nfce> buscar(@PathVariable int id) {
        return nfceService.buscarPorVenda(id).map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    @GetMapping("/vendas/{id}/nfce/xml")
    @PreAuthorize(Acesso.LER_NFE)
    public ResponseEntity<String> xml(@PathVariable int id) {
        return nfceService.buscarPorVenda(id)
                .map(nfce -> ResponseEntity.ok().contentType(MediaType.APPLICATION_XML)
                        .header(HttpHeaders.CONTENT_DISPOSITION,
                                "attachment; filename=\"" + nfce.chave() + "-procNFe.xml\"")
                        .body(nfce.xml()))
                .orElseThrow(() -> new IllegalArgumentException("Este pedido de venda não tem NFC-e."));
    }
}
