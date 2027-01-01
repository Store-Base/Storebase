package com.storebase.service;

import com.storebase.model.Empresa;
import com.storebase.model.Funcionario;
import com.storebase.model.Modulo;
import com.storebase.model.Ramo;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.repository.EmpresaRepository;
import com.storebase.repository.FuncionarioRepository;
import com.storebase.util.Contexto;
import com.storebase.util.TextoUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

@Service
public class EmpresaService {

    private static final int TAMANHO_NOME = 80;

    @Autowired
    private EmpresaRepository empresaRepository;

    @Autowired
    private FuncionarioRepository funcionarioRepository;

    @Autowired
    private AuditoriaService auditoria;

    @Autowired
    private CadastroCompartilhadoService cadastroCompartilhado;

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
     * Onde a chamada vai trabalhar, conforme o cabecalho X-Empresa. Sem ele, a primeira empresa da pessoa. Pedir o
     * que nao pode e recusado com 403.
     */
    public Contexto.Local localDe(Funcionario funcionario, String empresaPedida) {
        return empresaPedida == null
                ? primeiraDe(funcionario)
                : localDaEmpresa(funcionario, numero(empresaPedida));
    }

    private Contexto.Local primeiraDe(Funcionario funcionario) {
        if (funcionario.entraNa(Contexto.EMPRESA_PRINCIPAL)) {
            return new Contexto.Local(Contexto.EMPRESA_PRINCIPAL, null);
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
            return new Contexto.Local(id, null);
        }
        return empresaRepository.buscar(id).filter(Empresa::ativa).map(EmpresaService::local)
                .orElseThrow(() -> new AccessDeniedException(semAcesso));
    }

    private static Contexto.Local local(Empresa empresa) {
        return new Contexto.Local(empresa.id(), empresa.esquema());
    }

    private static int numero(String texto) {
        if (!texto.matches("\\d{1,9}")) {
            throw new AccessDeniedException("Empresa inválida.");
        }
        return Integer.parseInt(texto);
    }

    /** Nasce vazia, so com as formas de pagamento. Sem a lista de modulos, com todos ligados. */
    @Transactional
    public int cadastrar(String nome, Ramo ramo, List<Modulo> modulos, int funcionarioId) {
        int id = empresaRepository.inserir(conferirNome(nome, null));
        if (ramo != null || modulos != null) {
            empresaRepository.definirModulos(id, ramo,
                    modulos == null ? List.of(Modulo.values()) : semRepetir(modulos));
        }
        String esquema = empresaRepository.nomeDoEsquema(id);
        empresaRepository.definirEsquema(id, esquema);
        empresaRepository.montarEsquema(esquema);
        cadastroCompartilhado.preencher(esquema);
        auditoria.registrarCadastro(Entidade.EMPRESA, id);
        // Quem nao e administrador passa a entrar na empresa que criou.
        funcionarioRepository.buscarPorId(funcionarioId)
                .filter(funcionario -> !funcionario.entraNa(id))
                .ifPresent(funcionario -> funcionarioRepository.liberarEmpresa(funcionario, id));
        return id;
    }

    /** Sem a lista de modulos, o ramo e os modulos ficam como estao. */
    @Transactional
    public void atualizar(int id, String nome, boolean ativa, Ramo ramo, List<Modulo> modulos) {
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
        if (modulos != null) {
            empresaRepository.definirModulos(id, ramo, semRepetir(modulos));
        }
        auditoria.registrar(antes);
    }

    /** Na ordem do sistema, para a Auditoria nao acusar mudanca so de ordem. */
    private static List<Modulo> semRepetir(List<Modulo> modulos) {
        return Arrays.stream(Modulo.values()).filter(modulos::contains).toList();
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

    public boolean graficaHabilitada() {
        return empresaRepository.buscar(Contexto.empresa())
                .filter(e -> e.ativa() && e.modulos().contains(Modulo.GRAFICA)).isPresent();
    }
    public void conferirGrafica() {
        if (!graficaHabilitada()) throw new AccessDeniedException("Gráfica e personalizados não está habilitada nesta empresa.");
    }

    public boolean construcaoHabilitada() {
        return empresaRepository.buscar(Contexto.empresa())
                .filter(e -> e.ativa() && e.modulos().contains(Modulo.CONSTRUCAO)).isPresent();
    }
    public void conferirConstrucao() {
        if (!construcaoHabilitada()) throw new AccessDeniedException("Material de construção não está habilitado nesta empresa.");
    }

    public boolean academiaHabilitada() {
        return empresaRepository.buscar(Contexto.empresa())
                .filter(e -> e.ativa() && e.modulos().contains(Modulo.ACADEMIA) && e.modulos().contains(Modulo.ASSINATURAS)).isPresent();
    }
    public void conferirAcademia() {
        if (!academiaHabilitada()) throw new AccessDeniedException("Academia e Assinaturas precisam estar habilitadas nesta empresa.");
    }

    public boolean salaoHabilitado() {
        return empresaRepository.buscar(Contexto.empresa())
                .filter(e -> e.ativa() && e.modulos().contains(Modulo.SALAO) && e.modulos().contains(Modulo.SERVICOS)).isPresent();
    }
    public void conferirSalao() {
        if (!salaoHabilitado()) throw new AccessDeniedException("Salão e Serviços precisam estar habilitados nesta empresa.");
    }

    public boolean padariaHabilitada() {
        return empresaRepository.buscar(Contexto.empresa())
                .filter(e -> e.ativa() && e.modulos().contains(Modulo.PADARIA)).isPresent();
    }
    public boolean padariaProducaoHabilitada() {
        return empresaRepository.buscar(Contexto.empresa())
                .filter(e -> e.ativa() && e.modulos().contains(Modulo.PADARIA) && e.modulos().contains(Modulo.PRODUCAO)).isPresent();
    }
    public void conferirPadaria() {
        if (!padariaHabilitada()) throw new AccessDeniedException("Padaria não está habilitada nesta empresa.");
    }
    public void conferirPadariaProducao() {
        if (!padariaProducaoHabilitada()) throw new AccessDeniedException("Padaria e Produção precisam estar habilitadas.");
    }
    public boolean restauranteHabilitado() {
        return empresaRepository.buscar(Contexto.empresa())
                .filter(e -> e.ativa() && e.modulos().contains(Modulo.RESTAURANTE)).isPresent();
    }
    public void conferirRestaurante() {
        if (!restauranteHabilitado()) throw new AccessDeniedException("Restaurante não está habilitado nesta empresa.");
    }

    public boolean assistenciaHabilitada() {
        return empresaRepository.buscar(Contexto.empresa())
                .filter(e -> e.ativa() && e.modulos().contains(Modulo.ASSISTENCIA)
                        && e.modulos().contains(Modulo.SERVICOS)).isPresent();
    }

    public void conferirAssistencia() {
        if (!assistenciaHabilitada()) throw new AccessDeniedException("Assistência técnica e Ordens de serviço precisam estar habilitadas nesta empresa.");
    }

    public boolean oficinaHabilitada() {
        return empresaRepository.buscar(Contexto.empresa())
                .filter(e -> e.ativa() && e.modulos().contains(Modulo.OFICINA)
                        && e.modulos().contains(Modulo.SERVICOS)).isPresent();
    }

    public void conferirOficina() {
        if (!oficinaHabilitada()) throw new AccessDeniedException("Oficina e Serviços precisam estar habilitados nesta empresa.");
    }

    public boolean alugueisHabilitados() {
        return empresaRepository.buscar(Contexto.empresa())
                .filter(e -> e.ativa() && e.modulos().contains(Modulo.ALUGUEIS)).isPresent();
    }

    public void conferirAlugueis() {
        if (!alugueisHabilitados()) throw new AccessDeniedException("Aluguéis não estão habilitados nesta empresa.");
    }

    public boolean frotaHabilitada() {
        return empresaRepository.buscar(Contexto.empresa())
                .filter(e -> e.ativa() && e.modulos().contains(Modulo.FROTA)).isPresent();
    }

    public void conferirFrota() {
        if (!frotaHabilitada()) {
            throw new AccessDeniedException("Frota não está habilitada nesta empresa.");
        }
    }
}
