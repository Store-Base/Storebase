package com.storebase.controller;

import com.storebase.model.Empresa;
import com.storebase.model.Modulo;
import com.storebase.model.Ramo;
import com.storebase.security.Acesso;
import com.storebase.service.EmpresaService;
import com.storebase.service.FuncionarioService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/empresas")
@PreAuthorize(Acesso.EMPRESAS)
public class EmpresaController {

    @Autowired
    private EmpresaService empresaService;

    @Autowired
    private FuncionarioService funcionarioService;

    public record Dados(String nome, Boolean ativa, Ramo ramo, List<Modulo> modulos) {
    }

    @GetMapping
    public List<Empresa> listar() {
        return empresaService.listar();
    }

    /** As que aparecem na troca de empresa, no alto da tela. */
    @GetMapping("/minhas")
    @PreAuthorize(Acesso.TODOS)
    public List<Empresa> minhas(Authentication usuario) {
        return empresaService.doFuncionario(funcionarioService.buscarPorId(Integer.parseInt(usuario.getName())));
    }

    @PostMapping
    public ResponseEntity<Map<String, Integer>> cadastrar(@RequestBody Dados dados, Authentication usuario) {
        int id = empresaService.cadastrar(dados.nome(), dados.ramo(), dados.modulos(),
                Integer.parseInt(usuario.getName()));
        return ResponseEntity.status(201).body(Map.of("id", id));
    }

    @PutMapping("/{id}")
    public ResponseEntity<Void> atualizar(@PathVariable int id, @RequestBody Dados dados) {
        empresaService.atualizar(id, dados.nome(), !Boolean.FALSE.equals(dados.ativa()), dados.ramo(),
                dados.modulos());
        return ResponseEntity.noContent().build();
    }
}
