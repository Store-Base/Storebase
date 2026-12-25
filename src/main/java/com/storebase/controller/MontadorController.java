package com.storebase.controller;

import com.storebase.model.Montador;
import com.storebase.security.Acesso;
import com.storebase.service.MontadorService;
import com.storebase.util.UsuarioAtual;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Montador de relatorios. */
@RestController
@RequestMapping("/montador")
@PreAuthorize(Acesso.MONTADOR)
public class MontadorController {

    @Autowired
    private MontadorService service;

    @GetMapping("/fontes")
    public List<Montador.Fonte> fontes() {
        return service.fontes();
    }

    @PostMapping("/executar")
    public Montador.Resultado executar(@RequestBody Montador.Pedido pedido) {
        return service.executar(pedido);
    }

    @GetMapping("/salvos")
    public List<Montador.Salvo> salvos(Authentication usuario) {
        return service.salvos(Integer.parseInt(usuario.getName()));
    }

    @PostMapping("/salvos")
    public ResponseEntity<Void> criar(@RequestBody Montador.NovoSalvo novo, Authentication usuario) {
        service.salvar(null, novo, Integer.parseInt(usuario.getName()), UsuarioAtual.ehAdministrador(usuario));
        return ResponseEntity.status(201).build();
    }

    @PutMapping("/salvos/{id}")
    public ResponseEntity<Void> mudar(@PathVariable int id, @RequestBody Montador.NovoSalvo novo,
                                      Authentication usuario) {
        service.salvar(id, novo, Integer.parseInt(usuario.getName()), UsuarioAtual.ehAdministrador(usuario));
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/salvos/{id}")
    public ResponseEntity<Void> excluir(@PathVariable int id, Authentication usuario) {
        service.excluir(id, Integer.parseInt(usuario.getName()), UsuarioAtual.ehAdministrador(usuario));
        return ResponseEntity.noContent().build();
    }
}
