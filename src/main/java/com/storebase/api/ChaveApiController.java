package com.storebase.api;

import com.storebase.security.Acesso;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** A tela das chaves. Cada empresa ve e cria as suas. */
@RestController
@RequestMapping("/chaves-api")
@PreAuthorize(Acesso.API)
public class ChaveApiController {

    @Autowired
    private ChaveApiService service;

    @GetMapping
    public List<ChaveApi> listar() {
        return service.listar();
    }

    @GetMapping("/acessos")
    public List<ChaveApi.Acesso> acessos() {
        return service.acessos();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ChaveApi.Criada criar(@RequestBody ChaveApi.Nova nova, Authentication usuario) {
        return service.criar(nova, Integer.parseInt(usuario.getName()));
    }

    @DeleteMapping("/{id}")
    public void cancelar(@PathVariable int id, Authentication usuario) {
        service.cancelar(id, Integer.parseInt(usuario.getName()));
    }
}
