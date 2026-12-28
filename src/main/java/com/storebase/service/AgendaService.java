package com.storebase.service;

import com.storebase.model.Agenda.Configuracao;
import com.storebase.model.Agenda.Evento;
import com.storebase.model.Agenda.Mes;
import com.storebase.model.Agenda.Opcao;
import com.storebase.model.Agenda.Tarefa;
import com.storebase.model.Agenda.Vinculo;
import com.storebase.model.Funcionario;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.repository.AgendaRepository;
import com.storebase.repository.AgendaTecnicoRepository;
import com.storebase.repository.FuncionarioRepository;
import com.storebase.security.Tela;
import com.storebase.util.Contexto;
import com.storebase.util.TextoUtil;
import com.storebase.util.UsuarioAtual;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Cada um ve as tarefas que faz e as que criou; o administrador ve todas. Criar para outra pessoa e do
 * administrador, a menos que a loja libere em Configuracoes.
 */
@Service
public class AgendaService {

    private static final int LEMBRETE_MAXIMO = 43200;

    @Autowired
    private AgendaRepository repository;

    @Autowired
    private AgendaTecnicoRepository tecnicos;

    @Autowired
    private FuncionarioRepository funcionarioRepository;

    @Autowired
    private DespesaFixaService despesaFixaService;

    @Autowired
    private AuditoriaService auditoria;

    @Autowired
    private LixeiraService lixeira;

    @Autowired
    private FeriadoService feriadoService;

    @Autowired
    private AssinaturaService assinaturaService;

    public Mes mes(YearMonth mes, Integer pessoa) {
        LocalDate de = mes.atDay(1);
        LocalDate ate = mes.atEndOfMonth();
        Integer visivel = administrador() ? null : UsuarioAtual.id();
        return new Mes(repository.entre(de, ate, pessoa, visivel),
                repository.atrasadas(LocalDate.now(), pessoa, visivel), eventos(de, ate), feriadoService.entre(de, ate));
    }

    public List<Tarefa> lembretes() {
        return repository.lembretes(UsuarioAtual.id(), LocalDateTime.now(), repository.configuracao().horaSemHorario());
    }

    /** Quem pode receber tarefa: tem a Agenda e entra na empresa. */
    public List<Opcao> responsaveis() {
        boolean todos = administrador() || repository.configuracao().tarefaParaColega();
        return funcionarioRepository.listarTodos().stream().filter(AgendaService::usaAgenda)
                .filter(f -> todos || f.getId() == UsuarioAtual.id())
                .map(f -> new Opcao(f.getId(), f.getNome())).toList();
    }

    public List<Opcao> vinculos(Vinculo tipo, String busca) {
        exigir(tipo);
        return repository.opcoes(tipo, busca);
    }

    @Transactional
    public int cadastrar(Tarefa dados) {
        int id = repository.inserir(preparar(dados, null), UsuarioAtual.id());
        auditoria.registrarCadastro(Entidade.TAREFA, id);
        return id;
    }

    @Transactional
    public void atualizar(int id, Tarefa dados) {
        Tarefa atual = buscar(id);
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.TAREFA, id);
        repository.atualizar(id, preparar(dados, atual));
        auditoria.registrar(antes);
    }

    @Transactional
    public void concluir(int id, boolean concluida) {
        buscar(id);
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.TAREFA, id);
        repository.concluir(id, concluida ? UsuarioAtual.id() : null);
        auditoria.registrar(antes);
    }

    @Transactional
    public void excluir(int id) {
        Tarefa tarefa = buscar(id);
        if (!administrador() && tarefa.criadaPorId() != UsuarioAtual.id()) {
            throw new IllegalArgumentException("Só quem criou a tarefa ou o administrador pode excluir.");
        }
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.TAREFA, id);
        lixeira.guardar(Entidade.TAREFA, id);
        repository.excluir(id);
        auditoria.registrar(antes);
    }

    public Configuracao configuracao() {
        return repository.configuracao();
    }

    @Transactional
    public void salvarConfiguracao(Configuracao nova) {
        if (nova.horaSemHorario() == null) {
            throw new IllegalArgumentException("Informe a hora do aviso das tarefas sem horário.");
        }
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.CONFIGURACAO_AGENDA, 1);
        repository.salvarConfiguracao(nova);
        auditoria.registrar(antes);
    }

    private Tarefa buscar(int id) {
        Tarefa tarefa = repository.buscar(id).orElse(null);
        if (tarefa == null || !administrador() && tarefa.criadaPorId() != UsuarioAtual.id()
                && !Objects.equals(tarefa.responsavelId(), UsuarioAtual.id())
                && !repository.participa(id, UsuarioAtual.id())) {
            throw new IllegalArgumentException("Tarefa não encontrada.");
        }
        return tarefa;
    }

    /** As contas e ordens do mes, so das telas que a pessoa tem. */
    private List<Evento> eventos(LocalDate de, LocalDate ate) {
        Configuracao configuracao = repository.configuracao();
        List<Evento> eventos = new ArrayList<>();
        if (configuracao.mostrarContas() && tem(Tela.CONTAS_PAGAR)) {
            despesaFixaService.lancarPendentes();
            eventos.addAll(repository.contasAPagar(de, ate));
        }
        if (configuracao.mostrarContas() && tem(Tela.CONTAS_RECEBER)) {
            eventos.addAll(repository.contasAReceber(de, ate));
        }
        if (configuracao.mostrarOrdens() && tem(Tela.ORDENS_SERVICO)) {
            eventos.addAll(repository.ordens(de, ate));
            eventos.addAll(tecnicos.eventos(de, ate));
        }
        if (tem(Tela.ASSINATURAS)) {
            eventos.addAll(assinaturaService.eventosAgenda(de, ate));
        }
        return eventos;
    }

    private Tarefa preparar(Tarefa dados, Tarefa atual) {
        String titulo = TextoUtil.limitar(dados.titulo(), 120);
        if (titulo == null) {
            throw new IllegalArgumentException("Informe o que precisa ser feito.");
        }
        if (dados.data() == null) {
            throw new IllegalArgumentException("Informe o dia da tarefa.");
        }
        Integer minutos = dados.lembreteMinutos();
        if (minutos != null && (minutos < 0 || minutos > LEMBRETE_MAXIMO)) {
            throw new IllegalArgumentException("O aviso pode ser de até 30 dias antes.");
        }
        int responsavel = dados.responsavelId() == null ? UsuarioAtual.id() : dados.responsavelId();
        boolean mudou = atual == null || atual.responsavelId() != responsavel;
        if (mudou && responsaveis().stream().noneMatch(opcao -> opcao.id() == responsavel)) {
            throw new IllegalArgumentException(responsavel == UsuarioAtual.id()
                    ? "Você não tem a Agenda liberada."
                    : "Essa pessoa não pode receber a tarefa: confira se ela tem a Agenda liberada.");
        }
        Vinculo tipo = dados.vinculoId() == null ? null : dados.vinculoTipo();
        // O vinculo que ja estava continua, mesmo para quem nao tem a tela dele.
        if (tipo != null && (atual == null || atual.vinculoTipo() != tipo
                || !Objects.equals(atual.vinculoId(), dados.vinculoId()))) {
            exigir(tipo);
            repository.nomeDoVinculo(tipo, dados.vinculoId())
                    .orElseThrow(() -> new IllegalArgumentException("O registro ligado não foi encontrado."));
        }
        return new Tarefa(0, titulo, TextoUtil.limitar(dados.descricao(), 1000), responsavel, null, 0, null,
                dados.data(), dados.hora(), minutos, tipo, tipo == null ? null : dados.vinculoId(), null, null, null);
    }

    static void exigir(Vinculo tipo) {
        Tela tela = switch (tipo) {
            case CLIENTE -> Tela.CLIENTES;
            case FORNECEDOR -> Tela.FORNECEDORES;
            case ORDEM_SERVICO -> Tela.ORDENS_SERVICO;
            case CONTA_PAGAR -> Tela.CONTAS_PAGAR;
            case CONTA_RECEBER -> Tela.CONTAS_RECEBER;
            case VENDA -> Tela.VENDAS;
            case PEDIDO_COMPRA -> Tela.PEDIDOS_COMPRA;
            case ASSINATURA -> Tela.ASSINATURAS;
        };
        if (!tem(tela)) {
            throw new IllegalArgumentException("Você não tem acesso a esse tipo de registro.");
        }
    }

    static boolean usaAgenda(Funcionario funcionario) {
        boolean administrador = "ADMINISTRADOR".equals(funcionario.getCargo());
        return funcionario.getTelas().contains(Tela.AGENDA)
                && (administrador || funcionario.getEmpresas().contains(Contexto.empresa()));
    }

    private static Authentication autenticacao() {
        return SecurityContextHolder.getContext().getAuthentication();
    }

    private static boolean administrador() {
        return UsuarioAtual.ehAdministrador(autenticacao());
    }

    private static boolean tem(Tela tela) {
        return autenticacao().getAuthorities().stream().anyMatch(a -> tela.autoridade().equals(a.getAuthority()));
    }
}
