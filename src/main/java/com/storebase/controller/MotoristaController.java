package com.storebase.controller;

import com.storebase.model.Motorista;
import com.storebase.security.Acesso;
import com.storebase.service.MotoristaService;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "Frota")
@RestController
@RequestMapping("/frota/motoristas")
@PreAuthorize(Acesso.MOTORISTAS)
public class MotoristaController {
    private final MotoristaService service;

    public MotoristaController(MotoristaService service) {
        this.service = service;
    }

    @GetMapping
    public List<Motorista.Resumo> listar() {
        return service.listar();
    }

    @GetMapping("/{id}")
    public Motorista detalhar(@PathVariable int id) {
        return service.detalhar(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Motorista cadastrar(@RequestBody Motorista.Entrada entrada) {
        return service.salvar(null, entrada);
    }

    @PutMapping("/{id}")
    public Motorista atualizar(@PathVariable int id, @RequestBody Motorista.Entrada entrada) {
        return service.salvar(id, entrada);
    }
}
