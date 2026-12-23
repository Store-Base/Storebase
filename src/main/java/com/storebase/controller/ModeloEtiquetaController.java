package com.storebase.controller;

import com.storebase.model.ModeloEtiqueta;
import com.storebase.security.Acesso;
import com.storebase.service.ModeloEtiquetaService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/etiquetas/modelos")
@PreAuthorize(Acesso.ETIQUETAS)
public class ModeloEtiquetaController {

    @Autowired
    private ModeloEtiquetaService modeloService;

    @GetMapping
    public List<ModeloEtiqueta> listar() {
        return modeloService.listar();
    }

    @PostMapping
    public ResponseEntity<Map<String, Integer>> cadastrar(@RequestBody ModeloEtiqueta modelo) {
        return ResponseEntity.status(201).body(Map.of("id", modeloService.cadastrar(modelo)));
    }

    @PutMapping("/{id}")
    public ResponseEntity<Void> atualizar(@PathVariable int id, @RequestBody ModeloEtiqueta modelo) {
        modeloService.atualizar(id, modelo);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> excluir(@PathVariable int id) {
        modeloService.excluir(id);
        return ResponseEntity.noContent().build();
    }
}
