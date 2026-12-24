package com.storebase.controller;

import com.storebase.security.Acesso;
import com.storebase.service.GoogleService;
import com.storebase.service.NotionService;
import com.storebase.service.SincronizacaoService;
import com.storebase.util.UsuarioAtual;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/** Notion (da empresa, so o administrador configura) e Google Agenda (cada pessoa liga a sua). */
@RestController
@RequestMapping("/quadro")
@PreAuthorize(Acesso.QUADRO)
public class IntegracaoController {

    private static final String SO_ADMINISTRADOR = Acesso.QUADRO + " and " + Acesso.ADMINISTRADOR;

    @Autowired
    private NotionService notion;
    @Autowired
    private GoogleService google;
    @Autowired
    private SincronizacaoService sincronizacao;

    public record Token(String token) {
    }

    public record Quadro(String link, String nome) {
    }

    public record Opcoes(NotionService.Mapa mapa, boolean enviarVinculo, int intervaloMinutos) {
    }

    public record Ligado(boolean ligado) {
    }

    public record Credenciais(String clientId, String segredo, int intervaloMinutos, boolean enviarVinculo) {
    }

    public record Retorno(String endereco) {
    }

    public record Codigo(String codigo, String estado) {
    }

    @PostMapping("/sincronizar")
    public ResponseEntity<Void> sincronizar() {
        sincronizacao.agora();
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/notion")
    public NotionService.Situacao notion(Authentication quem) {
        return notion.situacao(UsuarioAtual.ehAdministrador(quem));
    }

    @PutMapping("/notion/token")
    @PreAuthorize(SO_ADMINISTRADOR)
    public ResponseEntity<Void> token(@RequestBody Token corpo) {
        notion.salvarToken(corpo.token());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/notion/criar")
    @PreAuthorize(SO_ADMINISTRADOR)
    public ResponseEntity<Void> criar(@RequestBody Quadro corpo) {
        notion.criarQuadro(corpo.link(), corpo.nome());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/notion/existente")
    @PreAuthorize(SO_ADMINISTRADOR)
    public ResponseEntity<Void> existente(@RequestBody Quadro corpo) {
        notion.usarQuadro(corpo.link());
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/notion/opcoes")
    @PreAuthorize(SO_ADMINISTRADOR)
    public ResponseEntity<Void> opcoes(@RequestBody Opcoes corpo) {
        notion.salvarOpcoes(corpo.mapa(), corpo.enviarVinculo(), corpo.intervaloMinutos());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/notion/previa")
    @PreAuthorize(SO_ADMINISTRADOR)
    public NotionService.Previa previa() {
        return notion.previa();
    }

    @PutMapping("/notion/ligado")
    @PreAuthorize(SO_ADMINISTRADOR)
    public ResponseEntity<Void> ligar(@RequestBody Ligado corpo) {
        notion.ligar(corpo.ligado());
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/notion")
    @PreAuthorize(SO_ADMINISTRADOR)
    public ResponseEntity<Void> desligarNotion() {
        notion.desligar();
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/google")
    public GoogleService.Situacao google(Authentication quem) {
        return google.situacao(UsuarioAtual.ehAdministrador(quem));
    }

    @PutMapping("/google/credenciais")
    @PreAuthorize(SO_ADMINISTRADOR)
    public ResponseEntity<Void> credenciais(@RequestBody Credenciais c) {
        google.configurar(c.clientId(), c.segredo(), c.intervaloMinutos(), c.enviarVinculo());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/google/autorizar")
    public Map<String, String> autorizar(@RequestBody Retorno corpo) {
        return Map.of("url", google.autorizar(corpo.endereco()));
    }

    @PostMapping("/google/retorno")
    public ResponseEntity<Void> retorno(@RequestBody Codigo corpo) {
        google.concluirEntrada(corpo.codigo(), corpo.estado());
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/google/conta")
    public ResponseEntity<Void> desligarGoogle() {
        google.desligar();
        return ResponseEntity.noContent().build();
    }
}
