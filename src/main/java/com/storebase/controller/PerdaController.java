package com.storebase.controller;

import com.storebase.model.Perda;
import com.storebase.security.Acesso;
import com.storebase.service.PerdaService;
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
@RequestMapping("/perdas")
@PreAuthorize(Acesso.PERDAS)
public class PerdaController {

    @Autowired
    private PerdaService perdaService;

    @GetMapping
    public List<Perda.Registro> listar(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate inicio,
                                       @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fim) {
        return perdaService.listar(inicio, fim);
    }

    @GetMapping("/analise")
    public Perda.Analise analisar(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate inicio,
                                  @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fim) {
        return perdaService.analisar(inicio, fim);
    }

    @PostMapping
    public ResponseEntity<Map<String, Integer>> registrar(@RequestBody Perda.Pedido pedido, Authentication usuario) {
        int id = perdaService.registrar(pedido, Integer.parseInt(usuario.getName()), administrador(usuario));
        return ResponseEntity.status(201).body(Map.of("id", id));
    }

    @PostMapping("/{id}/estorno")
    public ResponseEntity<Void> estornar(@PathVariable int id, @RequestBody Perda.Estorno estorno,
                                         Authentication usuario) {
        perdaService.estornar(id, estorno, Integer.parseInt(usuario.getName()), administrador(usuario));
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}/foto")
    public Map<String, String> foto(@PathVariable int id) {
        return Map.of("foto", perdaService.foto(id));
    }

    @GetMapping("/motivos")
    public List<Perda.Motivo> motivos() {
        return perdaService.motivos();
    }

    @PostMapping("/motivos")
    public ResponseEntity<Void> incluirMotivo(@RequestBody Perda.Motivo motivo) {
        perdaService.incluirMotivo(motivo.nome());
        return ResponseEntity.status(201).build();
    }

    @PutMapping("/motivos/{id}")
    public ResponseEntity<Void> atualizarMotivo(@PathVariable int id, @RequestBody Perda.Motivo motivo) {
        perdaService.atualizarMotivo(id, motivo.nome(), motivo.ativo());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/configuracao")
    public Perda.Configuracao configuracao() {
        return perdaService.configuracao();
    }

    /** So o administrador: quem mudasse o limite escaparia da senha. */
    @PutMapping("/configuracao")
    @PreAuthorize(Acesso.ADMINISTRADOR)
    public ResponseEntity<Void> salvarConfiguracao(@RequestBody Perda.Configuracao configuracao) {
        perdaService.salvarConfiguracao(configuracao);
        return ResponseEntity.noContent().build();
    }

    private static boolean administrador(Authentication usuario) {
        return usuario.getAuthorities().stream()
                .anyMatch(autoridade -> "ROLE_ADMINISTRADOR".equals(autoridade.getAuthority()));
    }
}
