package com.storebase.controller;

import com.storebase.model.EntradaNota;
import com.storebase.security.Acesso;
import com.storebase.service.EntradaNotaService;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/entradas")
@PreAuthorize(Acesso.ENTRADAS)
public class EntradaNotaController {

    private static final int TAMANHO_MAXIMO = 5 * 1024 * 1024;

    @Autowired
    private EntradaNotaService entradaService;

    @GetMapping
    @PreAuthorize(Acesso.LER_ENTRADAS)
    public List<EntradaNota> listar() {
        return entradaService.listar();
    }

    @Operation(summary = "Le o XML da NF-e e reconhece os produtos, sem gravar nada",
            description = "O corpo e o proprio arquivo, de ate 5 MB.")
    @PostMapping("/xml")
    public EntradaNota.Lida lerXml(InputStream corpo) throws IOException {
        byte[] xml = corpo.readNBytes(TAMANHO_MAXIMO + 1);
        if (xml.length > TAMANHO_MAXIMO) {
            throw new IllegalArgumentException("O arquivo passa de 5 MB.");
        }
        return entradaService.lerXml(xml);
    }

    @PostMapping
    public ResponseEntity<Map<String, Integer>> registrar(@RequestBody EntradaNota.Pedido nota,
                                                          Authentication usuario) {
        int id = entradaService.registrar(nota, Integer.parseInt(usuario.getName()));
        return ResponseEntity.status(201).body(Map.of("id", id));
    }
}
