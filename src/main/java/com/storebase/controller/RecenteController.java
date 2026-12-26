package com.storebase.controller;

import com.storebase.model.LinhaDoTempo;
import com.storebase.model.Recente;
import com.storebase.security.Acesso;
import com.storebase.security.Tela;
import com.storebase.service.PassosService;
import com.storebase.service.RecenteService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.*;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/** Abertos por ultimo e a linha do tempo. Cada um so ve o que as telas dele permitem. */
@RestController
@PreAuthorize(Acesso.TODOS)
public class RecenteController {

    @Autowired
    private RecenteService recentes;

    @Autowired
    private PassosService passos;

    public record Abertura(Recente.Tipo tipo, int id) {
    }

    @GetMapping("/recentes")
    public List<Recente> listar(Authentication usuario) {
        return recentes.listar(telas(usuario));
    }

    @PostMapping("/recentes")
    public ResponseEntity<Void> registrar(@RequestBody Abertura abertura, Authentication usuario) {
        recentes.registrar(abertura.tipo(), abertura.id(), telas(usuario));
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/historico/{tipo}/{id}")
    public List<LinhaDoTempo.Evento> historico(@PathVariable Recente.Tipo tipo, @PathVariable int id,
                                               Authentication usuario) {
        return passos.eventos(tipo, id, telas(usuario));
    }

    private static Set<Tela> telas(Authentication usuario) {
        Set<String> autoridades = usuario.getAuthorities().stream().map(GrantedAuthority::getAuthority)
                .collect(Collectors.toSet());
        return Arrays.stream(Tela.values()).filter(tela -> autoridades.contains(tela.autoridade()))
                .collect(Collectors.toCollection(() -> EnumSet.noneOf(Tela.class)));
    }
}
