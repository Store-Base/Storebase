package com.storebase.controller;

import com.storebase.model.Funcionario;
import com.storebase.security.Acesso;
import com.storebase.security.JwtUtil;
import com.storebase.service.FuncionarioService;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/funcionarios")
@PreAuthorize(Acesso.ADMINISTRADOR)
public class FuncionarioController {

    @Autowired
    private FuncionarioService funcionarioService;

    @Autowired
    private JwtUtil jwtUtil;

    @GetMapping
    public List<Funcionario> listarTodos() {
        return funcionarioService.listarTodos();
    }

    @GetMapping("/{id}")
    public ResponseEntity<Funcionario> buscarPorId(@PathVariable int id) {
        return ResponseEntity.ok(funcionarioService.buscarPorId(id));
    }

    @PostMapping
    public ResponseEntity<Void> cadastrar(@RequestBody Funcionario funcionario) {
        funcionarioService.cadastrar(funcionario);
        return ResponseEntity.status(201).build();
    }

    @PutMapping("/{id}")
    public ResponseEntity<Void> atualizar(@PathVariable int id, @RequestBody Funcionario funcionario) {
        funcionario.setId(id);
        funcionarioService.atualizar(funcionario);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deletar(@PathVariable int id) {
        funcionarioService.deletar(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/autenticar")
    @PreAuthorize("permitAll()")
    @SecurityRequirements // rota publica: sem cadeado no Swagger
    public ResponseEntity<Map<String, Object>> autenticar(@RequestBody Map<String, String> credenciais) {
        String login = credenciais.get("login");
        String senha = credenciais.get("senha");
        Funcionario funcionario = funcionarioService.autenticar(login, senha);

        return ResponseEntity.ok(sessao(funcionario));
    }

    /** Cada um troca a propria senha. O token antigo deixa de valer, e a resposta traz o novo. */
    @PutMapping("/minha-senha")
    @PreAuthorize("isAuthenticated()")
    public Map<String, Object> trocarSenha(@RequestBody TrocaSenha troca, Authentication usuario) {
        return sessao(funcionarioService.trocarSenha(
                Integer.parseInt(usuario.getName()), troca.senhaAtual(), troca.novaSenha()));
    }

    public record TrocaSenha(String senhaAtual, String novaSenha) {}

    private Map<String, Object> sessao(Funcionario funcionario) {
        Map<String, Object> sessao = new LinkedHashMap<>();
        sessao.put("id",    funcionario.getId());
        sessao.put("nome",  funcionario.getNome());
        sessao.put("cargo", funcionario.getCargo());
        sessao.put("telas", funcionario.getTelas());
        sessao.put("token", jwtUtil.gerarToken(funcionario));
        sessao.put("trocarSenha", funcionario.isTrocarSenha());
        return sessao;
    }
}
