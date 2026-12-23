package com.storebase.service;

import com.storebase.model.Empresa;
import com.storebase.model.Funcionario;
import com.storebase.model.Loja;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.repository.EmpresaRepository;
import com.storebase.repository.FuncionarioRepository;
import com.storebase.repository.LojaRepository;
import com.storebase.util.Contexto;
import com.storebase.util.TextoUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
public class EmpresaService {

    private static final int TAMANHO_NOME = 80;

    @Autowired
    private EmpresaRepository empresaRepository;

    @Autowired
    private LojaRepository lojaRepository;

    @Autowired
    private FuncionarioRepository funcionarioRepository;

    @Autowired
    private AuditoriaService auditoria;

    public List<Empresa> listar() {
        return empresaRepository.listar();
    }

    /** As empresas ativas em que a pessoa entra. */
    public List<Empresa> doFuncionario(Funcionario funcionario) {
        return empresaRepository.listar().stream()
                .filter(empresa -> empresa.ativa() && funcionario.entraNa(empresa.id()))
                .toList();
    }

    /**
     * Onde a chamada vai trabalhar, conforme os cabecalhos X-Empresa e X-Loja. Sem eles, a primeira empresa da pessoa
     * e a loja principal. Pedir o que nao pode e recusado com 403.
     */
    public Contexto.Local localDe(Funcionario funcionario, String empresaPedida, String lojaPedida) {
        Contexto.Local local = empresaPedida == null
                ? primeiraDe(funcionario)
                : localDaEmpresa(funcionario, numero(empresaPedida));
        int loja = lojaPedida == null ? Contexto.LOJA_PRINCIPAL : numero(lojaPedida);
        if (loja == Contexto.LOJA_PRINCIPAL) {
            return local;
        }
        Contexto.usar(local); // a loja e conferida no cadastro da propria empresa
        lojaRepository.buscar(loja).filter(Loja::ativa)
                .orElseThrow(() -> new AccessDeniedException("Esta loja não está disponível."));
        return local.naLoja(loja);
    }

    private Contexto.Local primeiraDe(Funcionario funcionario) {
        if (funcionario.entraNa(Contexto.EMPRESA_PRINCIPAL)) {
            return new Contexto.Local(Contexto.EMPRESA_PRINCIPAL, null, Contexto.LOJA_PRINCIPAL);
        }
        return doFuncionario(funcionario).stream().findFirst().map(EmpresaService::local)
                .orElseThrow(() -> new AccessDeniedException("Você não tem acesso a nenhuma empresa ativa."));
    }

    private Contexto.Local localDaEmpresa(Funcionario funcionario, int id) {
        String semAcesso = "Você não tem acesso a esta empresa.";
        if (!funcionario.entraNa(id)) {
            throw new AccessDeniedException(semAcesso);
        }
        // A principal nao pode ser desativada: nao precisa consultar.
        if (id == Contexto.EMPRESA_PRINCIPAL) {
            return new Contexto.Local(id, null, Contexto.LOJA_PRINCIPAL);
        }
        return empresaRepository.buscar(id).filter(Empresa::ativa).map(EmpresaService::local)
                .orElseThrow(() -> new AccessDeniedException(semAcesso));
    }

    private static Contexto.Local local(Empresa empresa) {
        return new Contexto.Local(empresa.id(), empresa.esquema(), Contexto.LOJA_PRINCIPAL);
    }

    private static int numero(String texto) {
        if (!texto.matches("\\d{1,9}")) {
            throw new AccessDeniedException("Empresa ou loja inválida.");
        }
        return Integer.parseInt(texto);
    }

    /** Nasce vazia, so com a loja principal e as formas de pagamento. */
    @Transactional
    public int cadastrar(String nome, int funcionarioId) {
        int id = empresaRepository.inserir(conferirNome(nome, null));
        String esquema = empresaRepository.nomeDoEsquema(id);
        empresaRepository.definirEsquema(id, esquema);
        empresaRepository.montarEsquema(esquema);
        auditoria.registrarCadastro(Entidade.EMPRESA, id);
        // Quem nao e administrador passa a entrar na empresa que criou.
        funcionarioRepository.buscarPorId(funcionarioId)
                .filter(funcionario -> !funcionario.entraNa(id))
                .ifPresent(funcionario -> funcionarioRepository.liberarEmpresa(funcionario, id));
        return id;
    }

    @Transactional
    public void atualizar(int id, String nome, boolean ativa) {
        empresaRepository.buscar(id)
                .orElseThrow(() -> new IllegalArgumentException("Empresa não encontrada com id: " + id));
        if (!ativa && id == Contexto.EMPRESA_PRINCIPAL) {
            throw new IllegalArgumentException("A primeira empresa não pode ser desativada.");
        }
        if (!ativa && id == Contexto.empresa()) {
            throw new IllegalArgumentException("Troque de empresa antes de desativar esta.");
        }
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.EMPRESA, id);
        empresaRepository.atualizar(id, conferirNome(nome, id), ativa);
        auditoria.registrar(antes);
    }

    private String conferirNome(String nome, Integer id) {
        String limpo = TextoUtil.limitar(nome, TAMANHO_NOME);
        if (limpo == null) {
            throw new IllegalArgumentException("Informe o nome da empresa.");
        }
        Optional<Empresa> igual = empresaRepository.listar().stream()
                .filter(empresa -> empresa.nome().equalsIgnoreCase(limpo) && (id == null || empresa.id() != id))
                .findFirst();
        if (igual.isPresent()) {
            throw new IllegalArgumentException("Já existe a empresa " + igual.get().nome() + ".");
        }
        return limpo;
    }

    /** Ao subir o servidor, as mudancas do schema.sql valem tambem para as outras empresas. */
    public void atualizarEsquemas() {
        empresaRepository.listar().stream().filter(empresa -> empresa.esquema() != null)
                .forEach(empresa -> empresaRepository.montarEsquema(empresa.esquema()));
    }

    /** Onde cada empresa ativa guarda os dados, para as tarefas que rodam sozinhas. */
    public List<Contexto.Local> locaisAtivos() {
        List<Contexto.Local> locais = new ArrayList<>();
        empresaRepository.listar().stream().filter(Empresa::ativa).forEach(empresa -> locais.add(local(empresa)));
        return locais;
    }
}
