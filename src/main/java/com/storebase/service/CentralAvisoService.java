package com.storebase.service;

import com.storebase.util.Quantidade;
import com.storebase.model.Agenda;
import com.storebase.model.Atendimento;
import com.storebase.model.Backup;
import com.storebase.model.CentralAvisos.Aviso;
import com.storebase.model.CentralAvisos.Configuracao;
import com.storebase.model.CentralAvisos.Novo;
import com.storebase.model.CentralAvisos.Regra;
import com.storebase.model.CentralAvisos.Resumo;
import com.storebase.model.CentralAvisos.Secao;
import com.storebase.model.CentralAvisos.Tipo;
import com.storebase.model.Produto;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.model.SituacaoEstoque;
import com.storebase.repository.AgendaRepository;
import com.storebase.repository.CentralAvisoRepository;
import com.storebase.repository.ExportacaoRepository;
import com.storebase.repository.FuncionarioRepository;
import com.storebase.security.Tela;
import com.storebase.util.Contexto;
import com.storebase.util.Dinheiro;
import com.storebase.util.Permissao;
import com.storebase.util.TextoUtil;
import com.storebase.util.UsuarioAtual;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Tudo o que precisa de atencao num lugar so. Cada um ve os avisos das telas que tem; o administrador escolhe o que
 * fica ligado, quem recebe e o que tambem sai pelo Telegram ou por e-mail.
 */
@Service
public class CentralAvisoService {

    private static final int DIAS_LEMBRETE = 7;

    private static final DateTimeFormatter DIA = DateTimeFormatter.ofPattern("dd/MM");
    private static final int LINHAS = 8;

    @Autowired
    private CentralAvisoRepository repository;
    @Autowired
    private AtendimentoService atendimento;
    @Autowired
    private ProdutoService produtos;
    @Autowired
    private BackupService backup;
    @Autowired
    private TelegramService telegram;
    @Autowired
    private AvisoEstoqueService email;
    @Autowired
    private ExportacaoRepository consultas;
    @Autowired
    private AgendaRepository agenda;
    @Autowired
    private FuncionarioRepository funcionarios;
    @Autowired
    private NegocioService negocio;
    @Autowired
    private VendaRepetidaService repetidas;
    @Autowired
    private AuditoriaService auditoria;

    public static String reais(BigDecimal valor) {
        return NumberFormat.getCurrencyInstance(Locale.forLanguageTag("pt-BR")).format(Dinheiro.arredondar(valor))
                .replace('\u00a0', ' ');
    }

    // --- a lista ---

    public List<Aviso> listar() {
        gerar(LocalDate.now());
        return visiveis();
    }

    /** O numero do sino. */
    public int naoLidos() {
        return (int) visiveis().stream().filter(a -> !a.lido()).count();
    }

    private List<Aviso> visiveis() {
        int usuario = UsuarioAtual.id();
        boolean administrador = Permissao.administrador();
        Map<Tipo, CentralAvisoRepository.Regra> regras = regras();
        return repository.listar(usuario).stream().filter(g -> {
            CentralAvisoRepository.Regra regra = regras.get(g.aviso().tipo());
            if (regra != null && !regra.ligado()) {
                return false;
            }
            if (administrador) {
                return true;
            }
            if (g.aviso().tipo() == Tipo.BACKUP || regra != null && !regra.destinatarios().isEmpty()
                    && !regra.destinatarios().contains(usuario)) {
                return false;
            }
            if (!g.usuarios().isEmpty() && !g.usuarios().contains(usuario)) {
                return false;
            }
            return g.telas().isEmpty() || g.telas().stream().anyMatch(t -> Permissao.tem(Tela.valueOf(t)));
        }).map(CentralAvisoRepository.Gravado::aviso).toList();
    }

    public void marcarLido(int id) {
        if (visiveis().stream().anyMatch(a -> a.id() == id)) {
            repository.marcarLido(id, UsuarioAtual.id());
        }
    }

    public void marcarTodos() {
        int usuario = UsuarioAtual.id();
        visiveis().stream().filter(a -> !a.lido()).forEach(a -> repository.marcarLido(a.id(), usuario));
    }

    public void publicar(Novo aviso) {
        repository.gravar(aviso);
    }

    // --- o que gera aviso ---

    /** Refaz os avisos das situacoes de agora. Os de acontecimento (automacao, marco) nao passam por aqui. */
    public void gerar(LocalDate hoje) {
        Atendimento.Configuracao c = atendimento.configuracao();
        LocalDate ateContas = hoje.plusDays(c.diasContas());
        substituir(Tipo.CONTA_PAGAR, repository.contasPagar(ateContas, hoje).stream()
                .map(p -> conta(Tipo.CONTA_PAGAR, "a pagar", p)).toList());
        substituir(Tipo.CONTA_RECEBER, repository.contasReceber(ateContas, hoje).stream()
                .map(p -> conta(Tipo.CONTA_RECEBER, "a receber", p)).toList());
        substituir(Tipo.ORCAMENTO, repository.orcamentos(hoje, hoje.plusDays(c.diasOrcamentos())).stream()
                .map(p -> new Novo(Tipo.ORCAMENTO, String.valueOf(p.id()), "Orçamento " + numero(p.id())
                        + " vence em " + DIA.format(p.data()), p.nome() + " · " + reais(p.valor()))).toList());
        substituir(Tipo.ORDEM_SERVICO, repository.ordens(hoje).stream()
                .map(p -> new Novo(Tipo.ORDEM_SERVICO, p.id() + ":" + p.situacao(), "Ordem de serviço "
                        + numero(p.id()) + ("pronta".equals(p.situacao()) ? " pronta para entregar"
                        : "chegou".equals(p.situacao()) ? ": a peça chegou" : " atrasada"),
                        p.nome())).toList());
        substituir(Tipo.ESTOQUE, produtos.listarEstoqueBaixo(null).stream().limit(200)
                .map(p -> new Novo(Tipo.ESTOQUE, p.getId() + ":" + p.getSituacaoEstoque(), (p.getSituacaoEstoque()
                        == SituacaoEstoque.CRITICO ? "Estoque crítico: " : "Estoque baixo: ") + p.getNome(),
                        Quantidade.formatar(p.getQuantidadeEstoque()) + " em estoque, mínimo de "
                                + Quantidade.formatar(p.getEstoqueMinimo()))).toList());
        substituir(Tipo.LEMBRETE_ITEM, repository.lembretes(hoje.plusDays(DIAS_LEMBRETE), hoje).stream()
                .map(p -> new Novo(Tipo.LEMBRETE_ITEM, p.id() + ":" + p.situacao(), "Lembrete "
                        + ("atrasado".equals(p.situacao()) ? "atrasado desde " : "para ") + DIA.format(p.data()),
                        p.nome())).toList());
        substituir(Tipo.VENDA_REPETIDA, repetidas.avisos(hoje));
        substituir(Tipo.CONSUMO, negocio.avisosDeConsumo());
        substituir(Tipo.DATA_COMERCIAL, negocio.avisosDeDatas(hoje));
        substituir(Tipo.BACKUP, falhaDoBackup());
    }

    private List<Novo> falhaDoBackup() {
        Backup.Estado estado = backup.situacao().estado();
        String titulo = switch (estado) {
            case FALHOU -> "A última tentativa de backup falhou";
            case ATRASADO -> "O backup está atrasado";
            case COPIA_FALHOU -> "A cópia do backup falhou";
            case EM_DIA, DESLIGADO -> null;
        };
        return titulo == null ? List.of() : List.of(new Novo(Tipo.BACKUP, estado.name(), titulo, null));
    }

    private void substituir(Tipo tipo, List<Novo> avisos) {
        avisos.forEach(repository::gravar);
        repository.manterSo(tipo, avisos.stream().map(Novo::chave).toList());
    }

    /** O nome fica no texto, que nao sai pelo Telegram nem por e-mail. */
    private static Novo conta(Tipo tipo, String nome, CentralAvisoRepository.Pendencia p) {
        boolean vencida = "vencida".equals(p.situacao());
        return new Novo(tipo, p.id() + ":" + p.situacao(), "Conta " + nome + (vencida ? " vencida em " : " vence em ")
                + DIA.format(p.data()) + ": " + reais(p.valor()), p.nome());
    }

    private static String numero(int id) {
        return String.format("%06d", id);
    }

    // --- canais de fora ---

    /** Uma vez por dia, na hora de cada tipo, o que ainda nao saiu. So os titulos, sem nomes de pessoas. */
    public void enviar(LocalDateTime agora) {
        for (CentralAvisoRepository.Regra r : regras().values()) {
            if (!r.ligado() || !r.telegram() && !r.email() || agora.getHour() < r.hora()
                    || agora.toLocalDate().equals(r.enviadoEm())) {
                continue;
            }
            List<String> titulos = repository.aEnviar(r.tipo());
            if (titulos.isEmpty()) {
                continue;
            }
            String texto = titulos.stream().collect(Collectors.joining("\n- ", "StoreBase, " + r.tipo().titulo()
                    + ":\n- ", ""));
            if (r.telegram()) {
                telegram.avisarDepois(texto);
            }
            if (r.email()) {
                email.enviarAviso(r.emails(), r.tipo().titulo(), texto);
            }
            repository.marcarEnviados(r.tipo());
            repository.registrarEnvio(r.tipo(), agora.toLocalDate());
        }
    }

    // --- configuracao ---

    public Configuracao configuracao() {
        Map<Tipo, CentralAvisoRepository.Regra> gravadas = regras();
        List<Regra> regras = Arrays.stream(Tipo.values()).map(tipo -> {
            CentralAvisoRepository.Regra r = gravadas.get(tipo);
            return r == null ? new Regra(tipo, tipo.titulo(), true, false, false, 8, List.of(), "")
                    : new Regra(tipo, tipo.titulo(), r.ligado(), r.telegram(), r.email(), r.hora(),
                    r.destinatarios(), r.emails());
        }).toList();
        List<Agenda.Opcao> pessoas = funcionarios.listarTodos().stream()
                .map(f -> new Agenda.Opcao(f.getId(), f.getNome())).toList();
        return new Configuracao(regras, pessoas, telegram.situacao().ligado(), email.buscar().servidorConfigurado());
    }

    @Transactional
    public void salvarRegra(Regra r) {
        if (r.tipo() == null || r.hora() < 0 || r.hora() > 23) {
            throw new IllegalArgumentException("Aviso ou hora inválidos.");
        }
        String emails = r.emails() == null ? "" : TextoUtil.limitar(r.emails(), 500);
        emails = emails == null ? "" : emails;
        if (r.email() && emails.isBlank()) {
            throw new IllegalArgumentException("Informe o e-mail que vai receber.");
        }
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.CENTRAL_AVISO, r.tipo().name());
        repository.salvarRegra(new CentralAvisoRepository.Regra(r.tipo(), r.ligado(), r.telegram(), r.email(),
                r.hora(), r.destinatarios() == null ? List.of() : r.destinatarios(), emails, null));
        auditoria.registrar(antes);
    }

    private Map<Tipo, CentralAvisoRepository.Regra> regras() {
        return repository.regras().stream()
                .collect(Collectors.toMap(CentralAvisoRepository.Regra::tipo, r -> r));
    }

    // --- resumo do dia ---

    public Resumo resumo() {
        LocalDate hoje = LocalDate.now();
        CentralAvisoRepository.Preferencia preferencia = repository.resumo(UsuarioAtual.id());
        boolean primeira = !preferencia.desligado() && !hoje.equals(preferencia.visto());
        List<Secao> secoes = primeira ? secoes(hoje) : List.of();
        return new Resumo(primeira && !secoes.isEmpty(), preferencia.desligado(), hoje, secoes);
    }

    public void verResumo() {
        repository.verResumo(UsuarioAtual.id(), LocalDate.now());
    }

    public void desligarResumo(boolean desligado) {
        repository.desligarResumo(UsuarioAtual.id(), desligado);
    }

    private List<Secao> secoes(LocalDate hoje) {
        List<Secao> secoes = new ArrayList<>();
        if (Permissao.tem(Tela.RELATORIO_VENDAS)) {
            ExportacaoRepository.Total v = consultas.vendasDoDia(hoje.minusDays(1));
            secoes.add(new Secao("Vendas de ontem", List.of(v.quantidade() + " venda(s), " + reais(v.valor())),
                    "/relatorios/vendas"));
        }
        secaoContas(secoes, hoje, Tela.CONTAS_PAGAR, "conta_pagar", "Contas a pagar", "/pagar");
        secaoContas(secoes, hoje, Tela.CONTAS_RECEBER, "conta_receber", "Contas a receber", "/receber");
        if (Permissao.tem(Tela.ESTOQUE) || Permissao.tem(Tela.PRODUTOS)) {
            List<String> criticos = produtos.listarEstoqueBaixo(null).stream()
                    .filter(p -> p.getSituacaoEstoque() == SituacaoEstoque.CRITICO).map(Produto::getNome).toList();
            adicionar(secoes, "Estoque crítico", criticos, Permissao.tem(Tela.ESTOQUE) ? "/estoque" : "/produtos");
        }
        if (Permissao.tem(Tela.AGENDA)) {
            adicionar(secoes, "Suas tarefas de hoje e atrasadas", agenda.entre(hoje.minusDays(60), hoje,
                            UsuarioAtual.id(), null).stream().filter(t -> t.concluidaEm() == null)
                    .map(t -> t.titulo()).toList(), "/agenda");
        }
        if (Permissao.tem(Tela.DATAS_COMERCIAIS)) {
            adicionar(secoes, "Datas comerciais chegando", negocio.avisosDeDatas(hoje).stream().map(Novo::titulo)
                    .toList(), "/datas-comerciais");
        }
        if (Permissao.tem(Tela.AVISOS)) {
            int novos = naoLidos();
            adicionar(secoes, "Central de avisos", novos == 0 ? List.of() : List.of(novos + " aviso(s) sem ler"),
                    "/avisos");
        }
        return secoes;
    }

    private void secaoContas(List<Secao> secoes, LocalDate hoje, Tela tela, String tabela, String titulo,
                             String caminho) {
        if (!Permissao.tem(tela)) {
            return;
        }
        ExportacaoRepository.Total vencendo = consultas.contas(tabela, hoje, false);
        ExportacaoRepository.Total atrasadas = consultas.contas(tabela, hoje, true);
        List<String> linhas = new ArrayList<>();
        if (vencendo.quantidade() > 0) {
            linhas.add("Vence hoje: " + vencendo.quantidade() + " (" + reais(vencendo.valor()) + ")");
        }
        if (atrasadas.quantidade() > 0) {
            linhas.add("Atrasadas: " + atrasadas.quantidade() + " (" + reais(atrasadas.valor()) + ")");
        }
        adicionar(secoes, titulo, linhas, caminho);
    }

    private static void adicionar(List<Secao> secoes, String titulo, List<String> linhas, String caminho) {
        if (linhas.isEmpty()) {
            return;
        }
        List<String> mostradas = linhas.size() <= LINHAS ? linhas : new ArrayList<>(linhas.subList(0, LINHAS));
        if (linhas.size() > LINHAS) {
            mostradas.add("e mais " + (linhas.size() - LINHAS));
        }
        secoes.add(new Secao(titulo, mostradas, caminho));
    }
}
