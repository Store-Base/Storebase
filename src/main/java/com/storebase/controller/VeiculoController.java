package com.storebase.controller;

import com.storebase.model.Veiculo;
import com.storebase.security.Acesso;
import com.storebase.service.VeiculoService;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "Frota")
@RestController
@RequestMapping("/frota/veiculos")
@PreAuthorize(Acesso.VEICULOS)
public class VeiculoController {
    private final VeiculoService service;

    public VeiculoController(VeiculoService service) {
        this.service = service;
    }

    @GetMapping
    public List<Veiculo> listar() {
        return service.listar();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Veiculo cadastrar(@RequestBody Veiculo entrada) {
        return service.cadastrar(entrada);
    }

    @PutMapping("/{id}")
    public Veiculo atualizar(@PathVariable int id, @RequestBody Veiculo entrada) {
        return service.atualizar(id, entrada);
    }
}
