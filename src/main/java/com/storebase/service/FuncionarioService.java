package com.storebase.service;

import com.storebase.model.Empresa;
import com.storebase.model.Funcionario;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.repository.ChatRepository;
import com.storebase.repository.EmpresaRepository;
import com.storebase.util.UsuarioAtual;
import com.storebase.repository.FuncionarioRepository;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

@Service
public class FuncionarioService {

    private static final int TAMANHO_MINIMO = 8;
    /** O BCrypt só usa os primeiros 72 bytes. */
    private static final int LIMITE_BCRYPT = 72;
    private static final String LOGIN_INVALIDO = "Login ou senha inválidos.";

    @Autowired
    private AuditoriaService auditoria;

    @Autowired
    private FuncionarioRepository funcionarioRepository;

    @Autowired
    private EmpresaRepository empresaRepository;

    @Autowired
    private ChatRepository chatRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private LimiteTentativasService limiteTentativas;

    private String hashSemDono;

    @PostConstruct
    void prepararHashSemDono() {
        hashSemDono = passwordEncoder.encode("ninguem");
    }

    @Transactional
    public void cadastrar(Funcionario funcionario) {
        if (funcionario.getLogin() == null || funcionario.getLogin().isBlank()) {
            throw new IllegalArgumentException("Login do funcionário não pode ser vazio.");
        }
        if (funcionario.getSenha() == null || funcionario.getSenha().isBlank()) {
            throw new IllegalArgumentException("Senha do funcionário não pode ser vazia.");
        }
        validarSenhaNova(funcionario.getSenha());
        funcionarioRepository.buscarPorLogin(funcionario.getLogin()).ifPresent(f -> {
            throw new IllegalArgumentException("Já existe um funcionário com o login: " + funcionario.getLogin());
        });
        conferirEmpresas(funcionario);
        funcionario.setSenha(passwordEncoder.encode(funcionario.getSenha()));
        funcionarioRepository.salvar(funcionario);
        auditoria.registrarCadastro(Entidade.FUNCIONARIO, funcionario.getId());
    }

    @Transactional
    public void atualizar(Funcionario funcionario) {
        Funcionario existente = buscarPorId(funcionario.getId());
        boolean trocouSenha = funcionario.getSenha() != null && !funcionario.getSenha().isBlank();
        if (trocouSenha) {
            validarSenhaNova(funcionario.getSenha());
            funcionario.setSenha(passwordEncoder.encode(funcionario.getSenha())); // gera novo hash
        } else {
            funcionario.setSenha(existente.getSenha()); // já é hash, copia sem reprocessar
        }
        boolean trocouCargo = !Objects.equals(funcionario.getCargo(), existente.getCargo());
        // Sem as telas no pedido, ficam as que a pessoa tinha. Com o cargo novo, valem as sugeridas dele.
        if (funcionario.semTelasInformadas() && !trocouCargo) {
            funcionario.setTelas(existente.getTelas());
        }
        boolean trocouTelas = !funcionario.getTelas().equals(existente.getTelas());
        if (!trocouTelas && existente.semTelasInformadas()) {
            funcionario.setTelas(null); // segue com as sugeridas, sem registrar uma mudanca que nao houve
        }
        conferirEmpresas(funcionario);
        if (funcionario.semEmpresasInformadas()) {
            funcionario.setEmpresas(existente.semEmpresasInformadas() ? null : existente.getEmpresas());
        }
        boolean trocouEmpresas = !funcionario.getEmpresas().equals(existente.getEmpresas());
        funcionario.setTrocarSenha(existente.isTrocarSenha() && !trocouSenha);
        funcionario.setVersaoSessao(existente.getVersaoSessao()
                + (trocouSenha || trocouCargo || trocouTelas || trocouEmpresas ? 1 : 0));
        gravar(funcionario);
        // Com a senha trocada por outra pessoa, quem entrar com ela nao pode ler a conversa que ja existia.
        if (trocouSenha && !Objects.equals(UsuarioAtual.id(), funcionario.getId())) {
            chatRepository.esconderHistorico(funcionario.getId());
        }
    }

    @Transactional
    public void deletar(int id) {
        Funcionario funcionario = buscarPorId(id);
        funcionario.setAtivo(false);
        gravar(funcionario);
    }

    public Funcionario buscarPorId(int id) {
        return funcionarioRepository.buscarPorId(id)
                .orElseThrow(() -> new IllegalArgumentException("Funcionário não encontrado com id: " + id));
    }

    public List<Funcionario> listarTodos() {
        return funcionarioRepository.listarTodos();
    }

    /** Para as acoes que pedem a senha de novo, como reabrir um mes. Errar muitas vezes bloqueia, como no login. */
    public void conferirSenha(int id, String senha) {
        Funcionario funcionario = buscarPorId(id);
        limiteTentativas.registrar(funcionario.getLogin());
        if (senha == null || !passwordEncoder.matches(senha, funcionario.getSenha())) {
            throw new IllegalArgumentException("A senha não confere.");
        }
        limiteTentativas.limpar(funcionario.getLogin());
    }

    public Funcionario autenticar(String login, String senha) {
        if (login == null || login.isBlank() || senha == null || senha.isEmpty()) {
            throw new IllegalArgumentException(LOGIN_INVALIDO);
        }
        limiteTentativas.registrar(login);
        Optional<Funcionario> funcionario = funcionarioRepository.buscarPorLogin(login);
        // Compara mesmo sem cadastro: a demora igual não revela quais logins existem.
        String hash = funcionario.map(Funcionario::getSenha).orElse(hashSemDono);
        if (!passwordEncoder.matches(senha, hash) || funcionario.isEmpty()) {
            throw new IllegalArgumentException(LOGIN_INVALIDO);
        }
        limiteTentativas.limpar(login);
        return funcionario.get();
    }

    /** A própria pessoa troca a senha. Devolve o cadastro já com a versão nova, para emitir outro token. */
    @Transactional
    public Funcionario trocarSenha(int id, String senhaAtual, String novaSenha) {
        Funcionario funcionario = buscarPorId(id);
        limiteTentativas.registrar(funcionario.getLogin());
        if (senhaAtual == null || !passwordEncoder.matches(senhaAtual, funcionario.getSenha())) {
            throw new IllegalArgumentException("A senha atual não confere.");
        }
        limiteTentativas.limpar(funcionario.getLogin());
        validarSenhaNova(novaSenha);
        if (novaSenha.equals(senhaAtual)) {
            throw new IllegalArgumentException("A nova senha precisa ser diferente da atual.");
        }
        funcionario.setSenha(passwordEncoder.encode(novaSenha));
        funcionario.setTrocarSenha(false);
        funcionario.setVersaoSessao(funcionario.getVersaoSessao() + 1);
        gravar(funcionario);
        return funcionario;
    }

    /** Bancos de antes da v1.2: grava o hash no lugar do texto e pede a troca, porque a senha ficou exposta. */
    public void protegerSenhasEmTextoPuro() {
        for (Funcionario funcionario : funcionarioRepository.listarComSenhaEmTextoPuro()) {
            funcionario.setSenha(passwordEncoder.encode(funcionario.getSenha()));
            funcionario.setTrocarSenha(true);
            gravar(funcionario);
        }
    }

    private void conferirEmpresas(Funcionario funcionario) {
        if (funcionario.semEmpresasInformadas()) {
            return;
        }
        if (funcionario.getEmpresas().isEmpty() && !"ADMINISTRADOR".equals(funcionario.getCargo())) {
            throw new IllegalArgumentException("Escolha ao menos uma empresa para o funcionário.");
        }
        List<Integer> existentes = empresaRepository.listar().stream().map(Empresa::id).toList();
        if (!existentes.containsAll(funcionario.getEmpresas())) {
            throw new IllegalArgumentException("Empresa não encontrada.");
        }
    }

    private void gravar(Funcionario funcionario) {
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.FUNCIONARIO, funcionario.getId());
        funcionarioRepository.atualizar(funcionario);
        auditoria.registrar(antes);
    }

    public boolean existeAdministrador() {
        return funcionarioRepository.existeAdministrador();
    }

    private static void validarSenhaNova(String senha) {
        if (senha == null || senha.isBlank() || senha.length() < TAMANHO_MINIMO) {
            throw new IllegalArgumentException("A senha precisa ter pelo menos " + TAMANHO_MINIMO + " caracteres.");
        }
        if (senha.getBytes(StandardCharsets.UTF_8).length > LIMITE_BCRYPT) {
            throw new IllegalArgumentException("A senha pode ter até " + LIMITE_BCRYPT + " caracteres. Acentos contam em dobro.");
        }
    }
}
