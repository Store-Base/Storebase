package com.storebase.controller;

import com.storebase.model.CentroCusto;
import com.storebase.security.Acesso;
import com.storebase.service.CentroCustoService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.Map;

/** Gastos por veiculo, obra ou setor. */
@RestController
@RequestMapping("/centros-custo")
@PreAuthorize(Acesso.CENTROS_CUSTO)
public class CentroCustoController {

    @Autowired
    private CentroCustoService service;

    @GetMapping
    public CentroCusto.Cadastro cadastro() {
        return service.cadastro();
    }

    @PostMapping("/grupos")
    public ResponseEntity<Map<String, Integer>> criarGrupo(@RequestBody CentroCusto.Grupo grupo) {
        return ResponseEntity.status(201).body(Map.of("id", service.salvarGrupo(null, grupo.nome())));
    }

    @PutMapping("/grupos/{id}")
    public ResponseEntity<Void> renomearGrupo(@PathVariable int id, @RequestBody CentroCusto.Grupo grupo) {
        service.salvarGrupo(id, grupo.nome());
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/grupos/{id}")
    public ResponseEntity<Void> excluirGrupo(@PathVariable int id) {
        service.excluirGrupo(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/itens")
    public ResponseEntity<Map<String, Integer>> criar(@RequestBody CentroCusto.Centro centro) {
        return ResponseEntity.status(201).body(Map.of("id", service.salvarCentro(null, centro)));
    }

    @PutMapping("/itens/{id}")
    public ResponseEntity<Void> atualizar(@PathVariable int id, @RequestBody CentroCusto.Centro centro) {
        service.salvarCentro(id, centro);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/itens/{id}")
    public ResponseEntity<Void> excluir(@PathVariable int id) {
        service.excluirCentro(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/relatorio")
    public CentroCusto.Relatorio relatorio(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataInicio,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataFim) {
        return service.relatorio(dataInicio, dataFim);
    }

    @GetMapping("/rateios/{origem}/{id}")
    public CentroCusto.Rateio rateio(@PathVariable String origem, @PathVariable long id) {
        return service.rateio(origem, id);
    }

    @PutMapping("/rateios/{origem}/{id}")
    public ResponseEntity<Void> ratear(@PathVariable String origem, @PathVariable long id,
                                       @RequestBody CentroCusto.Rateio rateio) {
        service.ratear(origem, id, rateio);
        return ResponseEntity.noContent().build();
    }
}
