package com.storebase.controller;

import com.storebase.model.Atendimento;
import com.storebase.security.Acesso;
import com.storebase.security.Tela;
import com.storebase.service.AtendimentoService;
import com.storebase.service.EnvioService;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.*;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@RestController
public class AtendimentoController {

    @Autowired
    private AtendimentoService atendimentoService;

    @Autowired
    private EnvioService envioService;

    @Operation(summary = "Alertas do Dashboard", description = "So os das telas de quem pergunta.")
    @GetMapping("/alertas")
    @PreAuthorize(Acesso.TODOS)
    public List<Atendimento.Alerta> alertas(Authentication usuario) {
        return atendimentoService.alertas(telas(usuario));
    }

    @Operation(summary = "Busca geral", description = "Procura so no que as telas de quem pergunta mostram.")
    @GetMapping("/busca")
    @PreAuthorize(Acesso.TODOS)
    public List<Atendimento.Achado> buscar(@RequestParam String q, Authentication usuario) {
        return atendimentoService.buscar(q, telas(usuario));
    }

    /** As mensagens sao usadas por quem envia; so Configuracoes grava. */
    @GetMapping("/atendimento/configuracao")
    @PreAuthorize(Acesso.TODOS)
    public Map<String, Object> configuracao() {
        return Map.of("configuracao", atendimentoService.configuracao(),
                "emailConfigurado", envioService.servidorConfigurado());
    }

    @PutMapping("/atendimento/configuracao")
    @PreAuthorize(Acesso.CONFIGURACOES)
    public ResponseEntity<Void> salvar(@RequestBody Atendimento.Configuracao configuracao) {
        atendimentoService.salvarConfiguracao(configuracao);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/ajuda/notas")
    @PreAuthorize(Acesso.TODOS)
    public List<Atendimento.Nota> notas() {
        return atendimentoService.notas();
    }

    @PutMapping("/ajuda/notas")
    @PreAuthorize(Acesso.CONFIGURACOES)
    public ResponseEntity<Void> salvarNota(@RequestBody Atendimento.Nota nota) {
        atendimentoService.salvarNota(nota);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/envios/orcamentos/{id}")
    @PreAuthorize(Acesso.ORCAMENTOS)
    public List<Atendimento.Envio> enviosDoOrcamento(@PathVariable int id) {
        return envioService.listar(Atendimento.TipoDocumento.ORCAMENTO, id);
    }

    @PostMapping("/envios/orcamentos/{id}")
    @PreAuthorize(Acesso.ORCAMENTOS)
    public ResponseEntity<Void> enviarOrcamento(@PathVariable int id, @RequestBody Atendimento.Email email,
                                                Authentication usuario) {
        return enviar(Atendimento.TipoDocumento.ORCAMENTO, id, email, usuario);
    }

    @GetMapping("/envios/vendas/{id}")
    @PreAuthorize(Acesso.LER_VENDA)
    public List<Atendimento.Envio> enviosDaVenda(@PathVariable int id) {
        return envioService.listar(Atendimento.TipoDocumento.VENDA, id);
    }

    @PostMapping("/envios/vendas/{id}")
    @PreAuthorize(Acesso.LER_VENDA)
    public ResponseEntity<Void> enviarVenda(@PathVariable int id, @RequestBody Atendimento.Email email,
                                            Authentication usuario) {
        return enviar(Atendimento.TipoDocumento.VENDA, id, email, usuario);
    }

    @GetMapping("/envios/ordens-servico/{id}")
    @PreAuthorize(Acesso.ORDENS_SERVICO)
    public List<Atendimento.Envio> enviosDaOrdem(@PathVariable int id) {
        return envioService.listar(Atendimento.TipoDocumento.ORDEM, id);
    }

    @PostMapping("/envios/ordens-servico/{id}")
    @PreAuthorize(Acesso.ORDENS_SERVICO)
    public ResponseEntity<Void> enviarOrdem(@PathVariable int id, @RequestBody Atendimento.Email email,
                                            Authentication usuario) {
        return enviar(Atendimento.TipoDocumento.ORDEM, id, email, usuario);
    }

    private ResponseEntity<Void> enviar(Atendimento.TipoDocumento tipo, int id, Atendimento.Email email,
                                        Authentication usuario) {
        envioService.enviar(tipo, id, email, Integer.parseInt(usuario.getName()));
        return ResponseEntity.noContent().build();
    }

    private static Set<Tela> telas(Authentication usuario) {
        Set<String> autoridades = usuario.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority).collect(Collectors.toSet());
        return Arrays.stream(Tela.values()).filter(tela -> autoridades.contains(tela.autoridade()))
                .collect(Collectors.toCollection(() -> EnumSet.noneOf(Tela.class)));
    }
}
