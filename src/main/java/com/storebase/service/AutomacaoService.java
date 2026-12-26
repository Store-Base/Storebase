package com.storebase.service;

import com.storebase.util.Quantidade;
import com.storebase.model.Agenda;
import com.storebase.model.Automacao.Acao;
import com.storebase.model.Automacao.Achado;
import com.storebase.model.Automacao.DescricaoEvento;
import com.storebase.model.Automacao.Evento;
import com.storebase.model.Automacao.Modelo;
import com.storebase.model.Automacao.Periodo;
import com.storebase.model.Automacao.Regra;
import com.storebase.model.Automacao.Repetida;
import com.storebase.model.Automacao.Painel;
import com.storebase.model.CentralAvisos.Novo;
import com.storebase.model.CentralAvisos.Tipo;
import com.storebase.model.Funcionario;
import com.storebase.model.PedidoCompra;
import com.storebase.model.Produto;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.repository.AgendaRepository;
import com.storebase.repository.AutomacaoRepository;
import com.storebase.repository.FuncionarioRepository;
import com.storebase.security.Tela;
import com.storebase.util.Dinheiro;
import com.storebase.util.Permissao;
import com.storebase.util.TextoUtil;
import com.storebase.util.UsuarioAtual;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Regras se/entao e tarefas repetidas. Uma regra so avisa, cria uma tarefa ou prepara um pedido de compra: nunca
 * vende, paga, exclui ou muda preco. Roda com o servidor ligado; o que ficou para tras sai quando ele volta.
 */
@Service
public class AutomacaoService {

    /** Ate onde uma tarefa atrasada ainda e criada depois de o computador ficar desligado. */
    private static final int ATRASO_MAXIMO = 31;

    private static final List<Modelo> MODELOS = List.of(
            new Modelo("Preparar compra do que está acabando", Evento.ESTOQUE_BAIXO, Acao.PEDIDO_COMPRA, 0,
                    BigDecimal.ZERO),
            new Modelo("Lembrar de pagar 3 dias antes", Evento.CONTA_PAGAR_VENCENDO, Acao.TAREFA, 3, BigDecimal.ZERO),
            new Modelo("Cobrar quem atrasou", Evento.CONTA_RECEBER_ATRASADA, Acao.TAREFA, 5, BigDecimal.ZERO),
            new Modelo("Retomar orçamento parado", Evento.ORCAMENTO_PARADO, Acao.TAREFA, 3, BigDecimal.ZERO),
            new Modelo("Avisar de ordem de serviço atrasada", Evento.OS_ATRASADA, Acao.AVISAR, 1, BigDecimal.ZERO),
            new Modelo("Parabenizar o cliente", Evento.ANIVERSARIO, Acao.TAREFA, 1, BigDecimal.ZERO),
            new Modelo("Agradecer um pedido de venda grande", Evento.VENDA_GRANDE, Acao.TAREFA, 0, new BigDecimal("1000")));

    @Autowired
    private AutomacaoRepository repository;
    @Autowired
    private AgendaRepository agendaRepository;
    @Autowired
    private FuncionarioRepository funcionarios;
    @Autowired
    private ProdutoService produtos;
    @Autowired
    private PedidoCompraService pedidos;
    @Autowired
    private CentralAvisoService central;
    @Autowired
    private FeriadoService feriados;
    @Autowired
    private AuditoriaService auditoria;
    @Autowired
    private ObjectProvider<PlatformTransactionManager> transacoes;

    public Painel tela() {
        List<Regra> regras = repository.regras().stream().filter(r -> Permissao.tem(r.evento().tela())).toList();
        Set<String> nomes = regras.stream().map(Regra::nome).collect(Collectors.toSet());
        return new Painel(regras,
                List.of(Evento.values()).stream().filter(e -> Permissao.tem(e.tela()))
                        .map(e -> new DescricaoEvento(e, e.titulo(), e.usaDias(), e.usaValor())).toList(),
                MODELOS.stream().filter(m -> Permissao.tem(m.evento().tela())).toList(),
                pessoas(), repository.categorias(),
                repository.registro().stream().filter(e -> nomes.contains(e.regra())).toList());
    }

    private List<Agenda.Opcao> pessoas() {
        return funcionarios.listarTodos().stream().filter(AgendaService::usaAgenda)
                .map(f -> new Agenda.Opcao(f.getId(), f.getNome())).toList();
    }

    @Transactional
    public int cadastrar(Regra dados) {
        int id = repository.inserir(conferir(dados), UsuarioAtual.id());
        auditoria.registrarCadastro(Entidade.AUTOMACAO, id);
        return id;
    }

    @Transactional
    public void atualizar(int id, Regra dados) {
        buscar(id);
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.AUTOMACAO, id);
        repository.atualizar(id, conferir(dados));
        auditoria.registrar(antes);
    }

    @Transactional
    public void ligar(int id, boolean ligada) {
        buscar(id);
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.AUTOMACAO, id);
        repository.ligar(id, ligada);
        auditoria.registrar(antes);
    }

    @Transactional
    public void excluir(int id) {
        buscar(id);
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.AUTOMACAO, id);
        repository.excluir(id);
        auditoria.registrar(antes);
    }

    /** O que a regra pegaria agora, sem fazer nada. */
    public List<String> testar(Regra dados) {
        return casos(conferir(dados), LocalDate.now()).stream().map(Achado::descricao).toList();
    }

    private Regra buscar(int id) {
        Regra regra = repository.regra(id)
                .orElseThrow(() -> new IllegalArgumentException("Automação não encontrada."));
        Permissao.exigir(regra.evento().tela());
        return regra;
    }

    private Regra conferir(Regra r) {
        String nome = TextoUtil.limitar(r.nome(), 100);
        if (nome == null || r.evento() == null || r.acao() == null) {
            throw new IllegalArgumentException("Informe o nome, o acontecimento e o que fazer.");
        }
        Permissao.exigir(r.evento().tela());
        if (r.acao() == Acao.PEDIDO_COMPRA) {
            if (r.evento() != Evento.ESTOQUE_BAIXO) {
                throw new IllegalArgumentException("Pedido de compra só vale para o estoque baixo.");
            }
            Permissao.exigir(Tela.PEDIDOS_COMPRA);
        }
        if (r.dias() < 0 || r.dias() > 730) {
            throw new IllegalArgumentException("Os dias vão de 0 a 730.");
        }
        BigDecimal valor = r.valor() == null ? Dinheiro.ZERO : Dinheiro.arredondar(r.valor());
        if (valor.signum() < 0) {
            throw new IllegalArgumentException("O valor não pode ser negativo.");
        }
        if (r.responsavelId() != null && pessoas().stream().noneMatch(p -> p.id() == r.responsavelId())) {
            throw new IllegalArgumentException("Essa pessoa não tem a Agenda liberada.");
        }
        return new Regra(r.id(), nome, r.evento(), r.acao(), r.dias(), valor, TextoUtil.limitar(r.categoria(), 100),
                r.responsavelId(), null, r.ligada(), r.ligadaEm(), r.criadaPor());
    }

    private List<Achado> casos(Regra r, LocalDate hoje) {
        if (r.evento() != Evento.ESTOQUE_BAIXO) {
            return repository.casos(r, hoje);
        }
        return produtos.listarEstoqueBaixo(null).stream()
                .filter(p -> r.categoria() == null || r.categoria().equals(p.getCategoria()))
                .map(p -> new Achado(String.valueOf(p.getId()), p.getId(), descrever(p))).toList();
    }

    private static String descrever(Produto p) {
        return p.getNome() + ": " + Quantidade.formatar(p.getQuantidadeEstoque()) + " em estoque, mínimo de "
                + Quantidade.formatar(p.getEstoqueMinimo());
    }

    /** Todas as regras ligadas da empresa atual. A falha de uma nao segura as outras. */
    public void executar(LocalDate hoje) {
        for (Regra r : repository.regras()) {
            if (!r.ligada()) {
                continue;
            }
            List<Achado> casos = casos(r, hoje);
            List<String> ativas = repository.ativas(r.id());
            Set<String> agora = casos.stream().map(Achado::chave).collect(Collectors.toSet());
            ativas.stream().filter(chave -> !agora.contains(chave)).forEach(chave -> repository.encerrar(r.id(), chave));
            List<Achado> novos = casos.stream().filter(c -> !ativas.contains(c.chave())).toList();
            if (novos.isEmpty()) {
                continue;
            }
            if (r.acao() == Acao.PEDIDO_COMPRA) {
                prepararPedidos(r, novos);
            } else {
                novos.forEach(achado -> agir(r, achado, hoje));
            }
        }
    }

    private void agir(Regra r, Achado achado, LocalDate hoje) {
        try {
            new TransactionTemplate(transacoes.getObject()).executeWithoutResult(status -> {
                String resultado;
                if (r.acao() == Acao.TAREFA) {
                    int responsavel = r.responsavelId() == null ? r.criadaPor() : r.responsavelId();
                    criarTarefa(r.nome(), achado.descricao(), responsavel, r.criadaPor(), hoje, null);
                    resultado = "Tarefa criada na Agenda.";
                } else {
                    central.publicar(new Novo(Tipo.AUTOMACAO, r.id() + ":" + achado.chave() + ":" + hoje, r.nome(),
                            achado.descricao(), Tipo.AUTOMACAO.caminho(), List.of(r.evento().tela()),
                            r.responsavelId() == null ? List.of() : List.of(r.responsavelId())));
                    resultado = "Aviso publicado na central.";
                }
                repository.registrar(r.id(), achado.chave(), achado.descricao(), resultado, true);
            });
        } catch (RuntimeException e) {
            repository.registrar(r.id(), achado.chave(), achado.descricao(), "Não deu certo: " + e.getMessage(), false);
        }
    }

    /** Um pedido por fornecedor, com o que falta para o minimo, descontado o que ja foi pedido. */
    private void prepararPedidos(Regra r, List<Achado> novos) {
        Map<Integer, PedidoCompra.Sugestao> sugestoes = pedidos.sugestoes().stream()
                .collect(Collectors.toMap(PedidoCompra.Sugestao::produtoId, s -> s));
        Map<Integer, List<Achado>> porFornecedor = new LinkedHashMap<>();
        for (Achado achado : novos) {
            PedidoCompra.Sugestao s = sugestoes.get(achado.id());
            if (s == null || s.estoqueMinimo().subtract(s.quantidade()).subtract(s.jaPedido()).signum() <= 0) {
                repository.registrar(r.id(), achado.chave(), achado.descricao(),
                        "Nada a pedir: já há pedido em aberto que cobre.", true);
            } else if (s.fornecedorId() == null) {
                repository.registrar(r.id(), achado.chave(), achado.descricao(),
                        "Sem fornecedor conhecido: faça o primeiro pedido à mão.", false);
            } else {
                porFornecedor.computeIfAbsent(s.fornecedorId(), f -> new ArrayList<>()).add(achado);
            }
        }
        porFornecedor.forEach((fornecedor, achados) -> {
            try {
                new TransactionTemplate(transacoes.getObject()).executeWithoutResult(status -> {
                    List<PedidoCompra.ItemEntrada> itens = achados.stream().map(a -> sugestoes.get(a.id()))
                            .map(s -> new PedidoCompra.ItemEntrada(s.produtoId(),
                                    s.estoqueMinimo().subtract(s.quantidade()).subtract(s.jaPedido()), s.custo())).toList();
                    int id = pedidos.registrar(new PedidoCompra.Entrada(fornecedor, null,
                            "Preparado pela automação " + r.nome() + ". Confira antes de enviar.", itens),
                            r.criadaPor());
                    achados.forEach(a -> repository.registrar(r.id(), a.chave(), a.descricao(),
                            "Pedido de compra " + String.format("%06d", id) + " preparado.", true));
                    central.publicar(new Novo(Tipo.AUTOMACAO, r.id() + ":pedido:" + id, "Pedido de compra "
                            + String.format("%06d", id) + " preparado para conferir", r.nome(), "/pedidos-compra",
                            List.of(Tela.PEDIDOS_COMPRA), List.of()));
                });
            } catch (RuntimeException e) {
                achados.forEach(a -> repository.registrar(r.id(), a.chave(), a.descricao(),
                        "Não deu certo: " + e.getMessage(), false));
            }
        });
    }

    private int criarTarefa(String titulo, String descricao, int responsavel, int autor, LocalDate data,
                            java.time.LocalTime hora) {
        return agendaRepository.inserir(new Agenda.Tarefa(0, TextoUtil.limitar(titulo, 120),
                TextoUtil.limitar(descricao, 1000), responsavel, null, autor, null, data, hora, null, null, null, null,
                null, null), autor);
    }

    // --- tarefas repetidas ---

    public List<Repetida> repetidas() {
        return repository.repetidas();
    }

    public List<Agenda.Opcao> responsaveis() {
        return pessoas();
    }

    @Transactional
    public int cadastrarRepetida(Repetida dados) {
        int id = repository.inserirRepetida(conferir(dados, null), UsuarioAtual.id());
        auditoria.registrarCadastro(Entidade.TAREFA_REPETIDA, id);
        gerarRepetidas(LocalDate.now());
        return id;
    }

    @Transactional
    public void atualizarRepetida(int id, Repetida dados) {
        Repetida atual = buscarRepetida(id);
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.TAREFA_REPETIDA, id);
        repository.atualizarRepetida(id, conferir(dados, atual));
        auditoria.registrar(antes);
    }

    /** As tarefas ja criadas ficam na Agenda. */
    @Transactional
    public void excluirRepetida(int id) {
        buscarRepetida(id);
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.TAREFA_REPETIDA, id);
        repository.excluirRepetida(id);
        auditoria.registrar(antes);
    }

    private Repetida buscarRepetida(int id) {
        return repository.repetida(id).orElseThrow(() -> new IllegalArgumentException("Tarefa repetida não encontrada."));
    }

    private Repetida conferir(Repetida r, Repetida atual) {
        String titulo = TextoUtil.limitar(r.titulo(), 120);
        if (titulo == null || r.periodo() == null || r.inicio() == null) {
            throw new IllegalArgumentException("Informe o que fazer, de quanto em quanto tempo e o primeiro dia.");
        }
        if (r.fim() != null && r.fim().isBefore(r.inicio())) {
            throw new IllegalArgumentException("O último dia não pode ser antes do primeiro.");
        }
        if (r.antecedencia() < 0 || r.antecedencia() > 60) {
            throw new IllegalArgumentException("A antecedência vai de 0 a 60 dias.");
        }
        int responsavel = r.responsavelId() == null ? UsuarioAtual.id() : r.responsavelId();
        if ((atual == null || atual.responsavelId() != responsavel)
                && pessoas().stream().noneMatch(p -> p.id() == responsavel)) {
            throw new IllegalArgumentException("Essa pessoa não tem a Agenda liberada.");
        }
        return new Repetida(r.id(), titulo, TextoUtil.limitar(r.descricao(), 1000), responsavel, null, r.periodo(),
                r.inicio(), r.fim(), r.hora(), r.antecedencia(), r.diaUtil(), r.ligada(), null, 0);
    }

    @Transactional
    public void gerarRepetidas(LocalDate hoje) {
        for (Repetida r : repository.repetidas()) {
            if (!r.ligada()) {
                continue;
            }
            LocalDate ate = hoje.plusDays(r.antecedencia());
            if (r.fim() != null && r.fim().isBefore(ate)) {
                ate = r.fim();
            }
            LocalDate de = r.geradaAte() == null ? r.inicio() : r.geradaAte().plusDays(1);
            if (de.isBefore(hoje.minusDays(ATRASO_MAXIMO))) {
                de = hoje.minusDays(ATRASO_MAXIMO);
            }
            for (LocalDate dia = de; !dia.isAfter(ate); dia = dia.plusDays(1)) {
                if (cai(r.periodo(), r.inicio(), dia)) {
                    criarTarefa(r.titulo(), r.descricao(), r.responsavelId(), r.criadaPor(),
                            r.diaUtil() ? proximoDiaUtil(dia) : dia, r.hora());
                }
            }
            if (!ate.isBefore(de)) {
                repository.geradaAte(r.id(), ate);
            }
        }
    }

    /** Dia 31 num mes curto cai no ultimo dia; 29/02 cai em 28/02 nos anos comuns. */
    static boolean cai(Periodo periodo, LocalDate inicio, LocalDate dia) {
        if (dia.isBefore(inicio)) {
            return false;
        }
        boolean diaDoMes = dia.getDayOfMonth() == Math.min(inicio.getDayOfMonth(), YearMonth.from(dia).lengthOfMonth());
        return switch (periodo) {
            case DIARIA -> true;
            case SEMANAL -> dia.getDayOfWeek() == inicio.getDayOfWeek();
            case MENSAL -> diaDoMes;
            case ANUAL -> diaDoMes && dia.getMonth() == inicio.getMonth();
        };
    }

    private LocalDate proximoDiaUtil(LocalDate dia) {
        Set<LocalDate> fechados = feriados.entre(dia, dia.plusDays(15)).stream()
                .map(com.storebase.model.Integracoes.Feriado::data).collect(Collectors.toSet());
        LocalDate util = dia;
        while (util.getDayOfWeek() == DayOfWeek.SATURDAY || util.getDayOfWeek() == DayOfWeek.SUNDAY
                || fechados.contains(util)) {
            util = util.plusDays(1);
        }
        return util;
    }
}
