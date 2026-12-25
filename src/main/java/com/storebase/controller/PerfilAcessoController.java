package com.storebase.controller;

import com.storebase.model.PerfilAcesso;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.repository.PerfilAcessoRepository;
import com.storebase.security.Acesso;
import com.storebase.security.Tela;
import com.storebase.service.AuditoriaService;
import com.storebase.util.TextoUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/** Os perfis salvos pela loja. Os prontos do sistema ficam nas telas. */
@RestController
@RequestMapping("/perfis-acesso")
@PreAuthorize(Acesso.ADMINISTRADOR)
public class PerfilAcessoController {

    private static final Set<String> TELAS = Arrays.stream(Tela.values()).map(Enum::name).collect(Collectors.toSet());

    @Autowired
    private PerfilAcessoRepository repository;

    @Autowired
    private AuditoriaService auditoria;

    @GetMapping
    public List<PerfilAcesso> listar() {
        return repository.listar();
    }

    /** Salvar com um nome que ja existe troca as telas dele. */
    @PostMapping
    public List<PerfilAcesso> salvar(@RequestBody PerfilAcesso perfil) {
        String nome = TextoUtil.limitar(perfil.nome(), 60);
        if (nome == null || perfil.telas() == null || perfil.telas().isEmpty() || !TELAS.containsAll(perfil.telas())) {
            throw new IllegalArgumentException("Informe o nome e marque ao menos uma tela.");
        }
        int id = repository.inserir(nome, perfil.telas().stream().distinct().toList());
        auditoria.registrarCadastro(Entidade.PERFIL_ACESSO, id);
        return repository.listar();
    }

    @DeleteMapping("/{id}")
    public List<PerfilAcesso> excluir(@PathVariable int id) {
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.PERFIL_ACESSO, id);
        repository.excluir(id);
        auditoria.registrar(antes);
        return repository.listar();
    }
}
