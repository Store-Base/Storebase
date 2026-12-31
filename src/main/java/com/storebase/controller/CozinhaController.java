package com.storebase.controller;

import com.storebase.model.Restaurante.*;
import com.storebase.security.Acesso;
import com.storebase.service.RestauranteService;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@Tag(name="Fila de preparo")
@RestController
@RequestMapping("/restaurante/cozinha")
@PreAuthorize(Acesso.COZINHA_RESTAURANTE+" or "+Acesso.RESTAURANTE)
public class CozinhaController {
    private final RestauranteService service;
    public CozinhaController(RestauranteService service) { this.service=service; }
    @GetMapping public List<Fila> fila() { return service.fila(); }
    @PutMapping("/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void preparar(@PathVariable int id,@RequestBody Mudanca e) { service.preparar(id,e); }
}
