package com.storebase.service;

import com.storebase.model.Agenda;
import com.storebase.model.Assinatura.Adesao;
import com.storebase.model.Assinatura.Cancelamento;
import com.storebase.model.Assinatura.Cobranca;
import com.storebase.model.Assinatura.Detalhe;
import com.storebase.model.Assinatura.Entrega;
import com.storebase.model.Assinatura.EntregaItens;
import com.storebase.model.Assinatura.Inadimplente;
import com.storebase.model.Assinatura.ItemCaixa;
import com.storebase.model.Assinatura.ItemCaixaEntrada;
import com.storebase.model.Assinatura.NovoUso;
import com.storebase.model.Assinatura.Painel;
import com.storebase.model.Assinatura.Pausa;
import com.storebase.model.Assinatura.Periodicidade;
import com.storebase.model.Assinatura.Plano;
import com.storebase.model.Assinatura.PlanoEntrada;
import com.storebase.model.Assinatura.Resumo;
import com.storebase.model.Assinatura.Situacao;
import com.storebase.model.Assinatura.SituacaoEntrega;
import com.storebase.model.Assinatura.TipoEvento;
import com.storebase.model.Assinatura.TipoMulta;
import com.storebase.model.Assinatura.TrocaPlano;
import com.storebase.model.OrigemEstoque;
import com.storebase.model.Produto;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.repository.AssinaturaRepository;
import com.storebase.repository.AssinaturaRepository.AssinaturaParaCobrar;
import com.storebase.repository.ContaReceberRepository;
import com.storebase.repository.FeriadoRepository;
import com.storebase.repository.ProdutoRepository;
import com.storebase.util.Dinheiro;
import com.storebase.util.Quantidade;
import com.storebase.util.TextoUtil;
import com.storebase.util.UsuarioAtual;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Modulo de assinaturas (N296 a N305): planos, adesao, cobranca automatica em Contas a receber e DRE, uso por ciclo,
 * troca de plano, pausa, inadimplencia (ligada a N54), cancelamento, caixa do mes (baixa estoque) e painel.
 * Nao cobra cartao sozinho: gera as contas a receber para baixa manual, boleto simulado ou link Stripe (teste).
 */
@Service
public class AssinaturaService {

    private static final DateTimeFormatter MES_BR = DateTimeFormatter.ofPattern("MM/yyyy");
    private static final BigDecimal CEM = new BigDecimal("100");

    @Autowired
    private AssinaturaRepository repository;

    @Autowired
    private ClienteService clienteService;

    @Autowired
    private ProdutoRepository produtoRepository;

    @Autowired
    private ContaReceberRepository contaReceberRepository;

    @Autowired
    private PlanoContaService planoContaService;

    @Autowired
    private FeriadoRepository feriados;

    @Autowired
    private BloqueioService bloqueioService;

    @Autowired
    private AuditoriaService auditoria;

    // --- Planos (N296) ---

    public List<Plano> listarPlanos() {
        return repository.listarPlanos();
    }

    @Transactional
    public Plano cadastrarPlano(PlanoEntrada entrada) {
        PlanoValidado v = validarPlano(entrada, true);
        int id = repository.inserirPlano(v.nome, v.descricao, v.valor, v.periodicidade, v.limiteUsos,
                v.diasTolerancia, v.fidelidadeMeses, v.multaCancelamento, v.multaTipo, v.planoContaId, v.incluiCaixa);
        repository.salvarItensPlano(id, v.itensCaixa);
        auditoria.registrarCadastro(Entidade.PLANO_ASSINATURA, id);
        return buscarPlano(id);
    }

    @Transactional
    public Plano atualizarPlano(int id, PlanoEntrada entrada) {
        Plano atual = buscarPlano(id);
        boolean ativo = entrada.ativo() == null ? atual.ativo() : entrada.ativo();
        PlanoValidado v = validarPlano(entrada, ativo);
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.PLANO_ASSINATURA, id);
        repository.atualizarPlano(id, v.nome, v.descricao, v.valor, v.periodicidade, v.limiteUsos, v.diasTolerancia,
                v.fidelidadeMeses, v.multaCancelamento, v.multaTipo, v.planoContaId, v.incluiCaixa, ativo);
        repository.salvarItensPlano(id, v.itensCaixa);
        auditoria.registrar(antes);
        return buscarPlano(id);
    }

    private Plano buscarPlano(int id) {
        return repository.buscarPlano(id)
                .orElseThrow(() -> new IllegalArgumentException("Plano de assinatura não encontrado."));
    }

    private record PlanoValidado(String nome, String descricao, BigDecimal valor, Periodicidade periodicidade,
                                 Integer limiteUsos, int diasTolerancia, Integer fidelidadeMeses,
                                 BigDecimal multaCancelamento, TipoMulta multaTipo, Integer planoContaId,
                                 boolean incluiCaixa, Map<Integer, BigDecimal> itensCaixa) {
    }

    private PlanoValidado validarPlano(PlanoEntrada e, boolean ativo) {
        if (e == null) {
            throw new IllegalArgumentException("Informe os dados do plano.");
        }
        String nome = TextoUtil.limitar(e.nome(), 120);
        if (nome == null) {
            throw new IllegalArgumentException("Informe o nome do plano.");
        }
        String descricao = TextoUtil.limitar(e.descricao(), 400);
        BigDecimal valor = Dinheiro.arredondar(e.valor());
        if (valor.signum() <= 0) {
            throw new IllegalArgumentException("O valor do plano deve ser maior que zero.");
        }
        Periodicidade periodicidade = e.periodicidade() == null ? Periodicidade.MENSAL : e.periodicidade();
        Integer limiteUsos = e.limiteUsos();
        if (limiteUsos != null && limiteUsos <= 0) {
            throw new IllegalArgumentException("O limite de usos deve ser maior que zero ou ficar vazio (ilimitado).");
        }
        int tolerancia = e.diasTolerancia() == null ? 5 : e.diasTolerancia();
        if (tolerancia < 0 || tolerancia > 90) {
            throw new IllegalArgumentException("Os dias de tolerância vão de 0 a 90.");
        }
        Integer fidelidade = e.fidelidadeMeses();
        if (fidelidade != null && fidelidade <= 0) {
            throw new IllegalArgumentException("A fidelidade mínima deve ser maior que zero ou ficar vazia.");
        }
        BigDecimal multa = e.multaCancelamento() == null ? null : Dinheiro.arredondar(e.multaCancelamento());
        TipoMulta multaTipo = e.multaTipo();
        if (multa != null) {
            if (multa.signum() < 0) {
                throw new IllegalArgumentException("A multa de cancelamento não pode ser negativa.");
            }
            if (multaTipo == null) {
                multaTipo = TipoMulta.PERCENTUAL;
            }
            if (multaTipo == TipoMulta.PERCENTUAL && multa.compareTo(CEM) > 0) {
                throw new IllegalArgumentException("A multa percentual vai de 0 a 100%.");
            }
        } else {
            multaTipo = null;
        }
        if (e.planoContaId() != null) {
            planoContaService.conferirTipo(e.planoContaId());
        }
        boolean incluiCaixa = Boolean.TRUE.equals(e.incluiCaixa());
        Map<Integer, BigDecimal> itens = incluiCaixa ? validarItensCaixa(e.itensCaixa()) : Map.of();
        return new PlanoValidado(nome, descricao, valor, periodicidade, limiteUsos, tolerancia, fidelidade, multa,
                multaTipo, e.planoContaId(), incluiCaixa, itens);
    }

    private Map<Integer, BigDecimal> validarItensCaixa(List<ItemCaixaEntrada> lista) {
        Map<Integer, BigDecimal> itens = new LinkedHashMap<>();
        if (lista == null) {
            return itens;
        }
        for (ItemCaixaEntrada item : lista) {
            if (item == null || item.produtoId() == null) {
                continue;
            }
            Produto produto = produtoRepository.buscarPorId(item.produtoId())
                    .orElseThrow(() -> new IllegalArgumentException("Produto da caixa não encontrado."));
            if (produto.isKit()) {
                throw new IllegalArgumentException("Escolha produtos individuais na caixa do mês, não kits.");
            }
            BigDecimal qtd = Quantidade.aceitar(item.quantidade());
            if (qtd == null || qtd.signum() <= 0) {
                throw new IllegalArgumentException("Informe uma quantidade maior que zero para " + produto.getNome() + ".");
            }
            if (qtd.scale() > produto.getCasasQuantidade()) {
                throw new IllegalArgumentException(produto.getNome() + " aceita no máximo "
                        + produto.getCasasQuantidade() + " casa(s) decimal(is).");
            }
            itens.merge(produto.getId(), qtd, BigDecimal::add);
        }
        return itens;
    }

    // --- Assinaturas: listar, detalhar, adesao (N297) ---

    public List<Resumo> listar(Situacao situacao) {
        gerarCobrancasPendentes();
        sincronizarInadimplencia();
        return repository.listarAssinaturas(situacao);
    }

    public Detalhe detalhar(int id) {
        gerarCobrancasPendentes();
        sincronizarInadimplencia();
        Resumo resumo = buscarResumo(id);
        return new Detalhe(resumo, repository.listarCobrancas(id), repository.listarUsos(id),
                repository.listarEventos(id));
    }

    @Transactional
    public Detalhe aderir(Adesao adesao, int funcionarioId) {
        if (adesao == null || adesao.clienteId() == null) {
            throw new IllegalArgumentException("Escolha o cliente.");
        }
        if (adesao.planoId() == null) {
            throw new IllegalArgumentException("Escolha o plano.");
        }
        clienteService.buscarPorId(adesao.clienteId());
        Plano plano = buscarPlano(adesao.planoId());
        if (!plano.ativo()) {
            throw new IllegalArgumentException("Este plano está desativado para novas adesões.");
        }
        BigDecimal valor = adesao.valor() == null ? plano.valor() : Dinheiro.arredondar(adesao.valor());
        if (valor.signum() <= 0) {
            throw new IllegalArgumentException("O valor da assinatura deve ser maior que zero.");
        }
        Periodicidade periodicidade = adesao.periodicidade() == null ? plano.periodicidade() : adesao.periodicidade();
        LocalDate inicio = adesao.inicio() == null ? LocalDate.now() : adesao.inicio();
        int diaVenc = adesao.diaVencimento() == null ? inicio.getDayOfMonth() : adesao.diaVencimento();
        if (diaVenc < 1 || diaVenc > 31) {
            throw new IllegalArgumentException("O dia de vencimento vai de 1 a 31.");
        }
        // Respeita o bloqueio de inadimplencia (N54) ao abrir nova recorrencia.
        bloqueioService.conferirAPrazo(adesao.clienteId(), valor, funcionarioId, "adesão à assinatura");

        boolean gerarPrimeira = adesao.gerarPrimeiraCobranca() == null || adesao.gerarPrimeiraCobranca();
        LocalDate primeiraCompetencia = inicio.withDayOfMonth(1);
        LocalDate vencimentoInicial = dataDoDia(YearMonth.from(inicio), diaVenc);
        if (vencimentoInicial.isBefore(inicio)) {
            vencimentoInicial = inicio;
        }
        LocalDate proxima = gerarPrimeira
                ? dataDoDia(YearMonth.from(inicio).plusMonths(periodicidade.meses()), diaVenc)
                : vencimentoInicial;

        String forma = TextoUtil.limitar(adesao.formaPagamento(), 40);
        String obs = TextoUtil.limitar(adesao.observacao(), 400);
        int id = repository.inserirAssinatura(adesao.clienteId(), plano.id(), valor, periodicidade, diaVenc, inicio,
                proxima, forma, obs, funcionarioId);
        repository.registrarEvento(id, TipoEvento.ADESAO,
                "Adesão ao plano " + plano.nome() + " (" + Dinheiro.formatar(valor) + ", "
                        + nomePeriodicidade(periodicidade) + ").", funcionarioId);
        if (gerarPrimeira) {
            lancarCobrancaCiclo(id, adesao.clienteId(), plano.nome(), plano.planoContaId(), valor,
                    primeiraCompetencia, vencimentoInicial, funcionarioId);
        }
        auditoria.registrarCadastro(Entidade.ASSINATURA, id);
        return detalhar(id);
    }

    // --- Cobranca automatica (N298) ---

    /**
     * Gera contas a receber para todos os ciclos vencidos/atuais de assinaturas ativas ou inadimplentes.
     * Idempotente: nunca duplica cobranca na mesma competencia.
     */
    @Transactional
    public int gerarCobrancasPendentes() {
        LocalDate hoje = LocalDate.now();
        List<AssinaturaParaCobrar> pendentes = repository.pendentesDeCobranca(hoje);
        int geradas = 0;
        Integer quem = UsuarioAtual.id();
        for (AssinaturaParaCobrar a : pendentes) {
            repository.travarAssinatura(a.id());
            LocalDate cursor = a.proximaCobranca();
            int funcionario = quem != null ? quem : (a.usuarioId() != null ? a.usuarioId() : 1);
            int limiteCiclos = 24;
            while (cursor != null && !cursor.isAfter(hoje) && limiteCiclos-- > 0) {
                LocalDate competencia = cursor.withDayOfMonth(1);
                if (!repository.existeCobranca(a.id(), competencia)) {
                    lancarCobrancaCiclo(a.id(), a.clienteId(), a.plano(), a.planoContaId(), a.valor(),
                            competencia, cursor, funcionario);
                    geradas++;
                }
                cursor = dataDoDia(YearMonth.from(cursor).plusMonths(a.periodicidade().meses()), a.diaVencimento());
            }
            repository.atualizarProximaCobranca(a.id(), cursor);
        }
        return geradas;
    }

    private void lancarCobrancaCiclo(int assinaturaId, int clienteId, String nomePlano, Integer planoContaId,
                                     BigDecimal valor, LocalDate competencia, LocalDate vencimento, int funcionarioId) {
        LocalDate vencUtil = feriados.diaUtil(vencimento);
        String descricao = TextoUtil.limitar("Assinatura " + nomePlano + " (" + competencia.format(MES_BR) + ")", 160);
        int contaId = contaReceberRepository.inserir(clienteId, null, descricao, 1, 1, valor, vencUtil, funcionarioId);
        planoContaService.classificarContaReceber(contaId, planoContaId, competencia);
        repository.inserirCobranca(assinaturaId, competencia, contaId, valor, vencUtil);
        repository.registrarEvento(assinaturaId, TipoEvento.COBRANCA,
                "Cobrança " + competencia.format(MES_BR) + " lançada em Contas a receber ("
                        + Dinheiro.formatar(valor) + ", vence em " + vencUtil + ").", funcionarioId);
    }

    // --- Uso do plano (N299) ---

    @Transactional
    public int registrarUso(int assinaturaId, NovoUso entrada, int funcionarioId) {
        repository.travarAssinatura(assinaturaId);
        Resumo a = buscarResumo(assinaturaId);
        if (a.situacao() != Situacao.ATIVA) {
            throw new IllegalArgumentException("Só assinaturas ativas podem registrar uso.");
        }
        LocalDate data = entrada == null || entrada.data() == null ? LocalDate.now() : entrada.data();
        int qtd = entrada == null || entrada.quantidade() == null ? 1 : entrada.quantidade();
        if (qtd <= 0) {
            throw new IllegalArgumentException("A quantidade usada deve ser maior que zero.");
        }
        LocalDate competencia = data.withDayOfMonth(1);
        if (a.limiteUsos() != null) {
            int jaUsado = repository.somaUsosNoCiclo(assinaturaId, competencia);
            if (jaUsado + qtd > a.limiteUsos()) {
                throw new IllegalArgumentException("Limite do ciclo atingido: já usou " + jaUsado + " de "
                        + a.limiteUsos() + " em " + competencia.format(MES_BR) + ".");
            }
        }
        String obs = entrada == null ? null : TextoUtil.limitar(entrada.observacao(), 200);
        int id = repository.inserirUso(assinaturaId, competencia, data, qtd, obs, funcionarioId);
        repository.registrarEvento(assinaturaId, TipoEvento.USO,
                "Uso registrado (" + qtd + "x em " + data + ")" + (obs != null ? ": " + obs : "."), funcionarioId);
        return id;
    }

    @Transactional
    public void estornarUso(int assinaturaId, int usoId, int funcionarioId) {
        repository.travarAssinatura(assinaturaId);
        if (repository.usoDaAcademia(usoId)) {
            throw new IllegalArgumentException("Estorne esta entrada na frequência da Academia.");
        }
        estornarUsoAcademia(assinaturaId, usoId, funcionarioId);
    }

    /** Chamado pela Academia, dentro da transação que também estorna a frequência. */
    void estornarUsoAcademia(int assinaturaId, int usoId, int funcionarioId) {
        repository.travarAssinatura(assinaturaId);
        buscarResumo(assinaturaId);
        if (repository.estornarUso(usoId, assinaturaId) == 0) {
            throw new IllegalArgumentException("Registro de uso não encontrado ou já estornado.");
        }
        repository.registrarEvento(assinaturaId, TipoEvento.USO, "Uso #" + usoId + " estornado.", funcionarioId);
    }

    // --- Troca de plano (N300) ---

    @Transactional
    public Detalhe trocarPlano(int assinaturaId, TrocaPlano dados, int funcionarioId) {
        if (dados == null || dados.novoPlanoId() == null) {
            throw new IllegalArgumentException("Escolha o novo plano.");
        }
        repository.travarAssinatura(assinaturaId);
        Resumo atual = buscarResumo(assinaturaId);
        if (atual.situacao() == Situacao.CANCELADA) {
            throw new IllegalArgumentException("Assinatura cancelada não pode trocar de plano.");
        }
        Plano novo = buscarPlano(dados.novoPlanoId());
        if (!novo.ativo()) {
            throw new IllegalArgumentException("O novo plano está desativado.");
        }
        BigDecimal novoValor = dados.novoValor() == null ? novo.valor() : Dinheiro.arredondar(dados.novoValor());
        if (novoValor.signum() <= 0) {
            throw new IllegalArgumentException("O novo valor deve ser maior que zero.");
        }
        Periodicidade novaPer = dados.novaPeriodicidade() == null ? novo.periodicidade() : dados.novaPeriodicidade();
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.ASSINATURA, assinaturaId);
        repository.trocarPlano(assinaturaId, novo.id(), novoValor, novaPer);

        BigDecimal diferenca = dados.diferencaProporcional() == null ? BigDecimal.ZERO
                : Dinheiro.arredondar(dados.diferencaProporcional());
        if (diferenca.signum() < 0) {
            throw new IllegalArgumentException("A diferença proporcional não pode ser negativa.");
        }
        if (diferenca.signum() > 0 && !Boolean.TRUE.equals(dados.aplicarProximoCiclo())) {
            LocalDate hoje = LocalDate.now();
            String desc = TextoUtil.limitar("Ajuste troca de plano: " + atual.plano() + " → " + novo.nome(), 160);
            int contaId = contaReceberRepository.inserir(atual.clienteId(), null, desc, 1, 1, diferenca,
                    feriados.diaUtil(hoje), funcionarioId);
            planoContaService.classificarContaReceber(contaId, novo.planoContaId(), hoje.withDayOfMonth(1));
        }
        String obs = TextoUtil.limitar(dados.observacao(), 200);
        repository.registrarEvento(assinaturaId, TipoEvento.TROCA_PLANO,
                "Plano alterado de " + atual.plano() + " (" + Dinheiro.formatar(atual.valor()) + ") para "
                        + novo.nome() + " (" + Dinheiro.formatar(novoValor) + ")"
                        + (diferenca.signum() > 0 ? " com ajuste de " + Dinheiro.formatar(diferenca) : "")
                        + (obs != null ? ". " + obs : "."), funcionarioId);
        auditoria.registrar(antes);
        return detalhar(assinaturaId);
    }

    // --- Pausa / trancamento (N301) ---

    @Transactional
    public Detalhe pausar(int assinaturaId, Pausa dados, int funcionarioId) {
        repository.travarAssinatura(assinaturaId);
        Resumo atual = buscarResumo(assinaturaId);
        if (atual.situacao() != Situacao.ATIVA) {
            throw new IllegalArgumentException("Só assinaturas ativas podem ser pausadas.");
        }
        String motivo = dados == null ? null : TextoUtil.limitar(dados.motivo(), 200);
        if (motivo == null) {
            throw new IllegalArgumentException("Informe o motivo da pausa.");
        }
        LocalDate hoje = LocalDate.now();
        LocalDate retorno = dados.retornoPrevisto();
        if (retorno != null && !retorno.isAfter(hoje)) {
            throw new IllegalArgumentException("A data prevista de retorno deve ser depois de hoje.");
        }
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.ASSINATURA, assinaturaId);
        repository.pausar(assinaturaId, hoje, retorno, motivo);
        repository.registrarEvento(assinaturaId, TipoEvento.PAUSA,
                "Assinatura pausada: " + motivo + (retorno != null ? " (retorno previsto: " + retorno + ")" : "") + ".",
                funcionarioId);
        auditoria.registrar(antes);
        return detalhar(assinaturaId);
    }

    @Transactional
    public Detalhe retomar(int assinaturaId, int funcionarioId) {
        repository.travarAssinatura(assinaturaId);
        Resumo atual = buscarResumo(assinaturaId);
        if (atual.situacao() != Situacao.PAUSADA) {
            throw new IllegalArgumentException("Esta assinatura não está pausada.");
        }
        LocalDate hoje = LocalDate.now();
        // Ao retomar, nao cobra os meses em que ficou pausada.
        LocalDate proxima = dataDoDia(YearMonth.from(hoje), atual.diaVencimento());
        if (!proxima.isAfter(hoje)) {
            proxima = dataDoDia(YearMonth.from(hoje).plusMonths(1), atual.diaVencimento());
        }
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.ASSINATURA, assinaturaId);
        repository.retomar(assinaturaId, proxima);
        repository.registrarEvento(assinaturaId, TipoEvento.RETOMADA,
                "Assinatura retomada. Próxima cobrança em " + proxima + ".", funcionarioId);
        auditoria.registrar(antes);
        return detalhar(assinaturaId);
    }

    // --- Inadimplencia (N302, ligada a N54) ---

    public List<Inadimplente> listarInadimplentes() {
        gerarCobrancasPendentes();
        sincronizarInadimplencia();
        return repository.listarInadimplentes();
    }

    @Transactional
    public void sincronizarInadimplencia() {
        for (int id : repository.atrasadasAcimaDaTolerancia()) {
            repository.alterarSituacao(id, Situacao.INADIMPLENTE);
            repository.registrarEvento(id, TipoEvento.INADIMPLENCIA,
                    "Marcada como inadimplente por atraso acima do prazo de tolerância do plano.", UsuarioAtual.id());
        }
        for (int id : repository.inadimplentesQuitadas()) {
            repository.alterarSituacao(id, Situacao.ATIVA);
            repository.registrarEvento(id, TipoEvento.REGULARIZACAO,
                    "Regularizada automaticamente após quitação das cobranças vencidas.", UsuarioAtual.id());
        }
    }

    @Transactional
    public Detalhe suspenderPorInadimplencia(int assinaturaId, int funcionarioId) {
        repository.travarAssinatura(assinaturaId);
        Resumo atual = buscarResumo(assinaturaId);
        if (atual.situacao() == Situacao.CANCELADA) {
            throw new IllegalArgumentException("Assinatura cancelada não pode ser suspensa.");
        }
        if (atual.cobrancasVencidas() == 0) {
            throw new IllegalArgumentException("Esta assinatura não tem cobranças vencidas em aberto.");
        }
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.ASSINATURA, assinaturaId);
        repository.alterarSituacao(assinaturaId, Situacao.INADIMPLENTE);
        repository.registrarEvento(assinaturaId, TipoEvento.INADIMPLENCIA,
                "Suspensa manualmente por inadimplência (" + atual.cobrancasVencidas() + " cobrança(s) vencida(s)).",
                funcionarioId);
        auditoria.registrar(antes);
        return detalhar(assinaturaId);
    }

    @Transactional
    public Detalhe reativarInadimplente(int assinaturaId, int funcionarioId) {
        repository.travarAssinatura(assinaturaId);
        Resumo atual = buscarResumo(assinaturaId);
        if (atual.situacao() != Situacao.INADIMPLENTE) {
            throw new IllegalArgumentException("Esta assinatura não está marcada como inadimplente.");
        }
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.ASSINATURA, assinaturaId);
        repository.alterarSituacao(assinaturaId, Situacao.ATIVA);
        repository.registrarEvento(assinaturaId, TipoEvento.REGULARIZACAO,
                "Reativada manualmente pelo funcionário.", funcionarioId);
        auditoria.registrar(antes);
        return detalhar(assinaturaId);
    }

    // --- Cancelamento (N303) ---

    @Transactional
    public Detalhe cancelar(int assinaturaId, Cancelamento dados, int funcionarioId) {
        repository.travarAssinatura(assinaturaId);
        Resumo atual = buscarResumo(assinaturaId);
        if (atual.situacao() == Situacao.CANCELADA) {
            throw new IllegalArgumentException("Esta assinatura já foi cancelada.");
        }
        String motivo = dados == null ? null : TextoUtil.limitar(dados.motivo(), 200);
        if (motivo == null) {
            throw new IllegalArgumentException("Informe o motivo do cancelamento.");
        }
        LocalDate hoje = LocalDate.now();
        BigDecimal multa = dados.multa() == null ? null : Dinheiro.arredondar(dados.multa());
        if (multa != null && multa.signum() < 0) {
            throw new IllegalArgumentException("A multa de cancelamento não pode ser negativa.");
        }
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.ASSINATURA, assinaturaId);
        int canceladas = 0;
        if (Boolean.TRUE.equals(dados.cancelarCobrancasAbertas())) {
            for (int contaId : repository.contasAbertasDaAssinatura(assinaturaId, hoje)) {
                contaReceberRepository.cancelar(contaId);
                canceladas++;
            }
        }
        Integer contaMultaId = null;
        if (multa != null && multa.signum() > 0) {
            LocalDate vencMulta = dados.vencimentoMulta() == null ? hoje : dados.vencimentoMulta();
            Plano plano = buscarPlano(atual.planoId());
            String desc = TextoUtil.limitar("Multa de cancelamento — Assinatura " + atual.plano(), 160);
            contaMultaId = contaReceberRepository.inserir(atual.clienteId(), null, desc, 1, 1, multa,
                    feriados.diaUtil(vencMulta), funcionarioId);
            planoContaService.classificarContaReceber(contaMultaId, plano.planoContaId(), hoje.withDayOfMonth(1));
        }
        repository.cancelar(assinaturaId, hoje, motivo, multa, contaMultaId);
        repository.registrarEvento(assinaturaId, TipoEvento.CANCELAMENTO,
                "Assinatura cancelada: " + motivo
                        + (canceladas > 0 ? " (" + canceladas + " cobrança(s) futura(s) cancelada(s))" : "")
                        + (multa != null && multa.signum() > 0 ? " — multa " + Dinheiro.formatar(multa) : "") + ".",
                funcionarioId);
        auditoria.registrar(antes);
        return detalhar(assinaturaId);
    }

    // --- Caixa do mes (N304) ---

    public List<Entrega> listarEntregas(String mes) {
        return repository.listarEntregas(competencia(mes));
    }

    @Transactional
    public int gerarEntregasMes(String mes, int funcionarioId) {
        return repository.gerarEntregasCompetencia(competencia(mes), funcionarioId);
    }

    @Transactional
    public Entrega atualizarItensEntrega(int entregaId, EntregaItens dados) {
        repository.travarEntrega(entregaId);
        Entrega entrega = buscarEntrega(entregaId);
        if (entrega.situacao() != SituacaoEntrega.PENDENTE) {
            throw new IllegalArgumentException("Só é possível ajustar itens de uma caixa pendente.");
        }
        Map<Integer, BigDecimal> itens = validarItensCaixa(dados == null ? null : dados.itens());
        String obs = dados == null ? null : TextoUtil.limitar(dados.observacao(), 250);
        repository.salvarItensEntrega(entregaId, itens, obs);
        return buscarEntrega(entregaId);
    }

    @Transactional
    public Entrega confirmarEntrega(int entregaId, int funcionarioId) {
        repository.travarEntrega(entregaId);
        Entrega entrega = buscarEntrega(entregaId);
        if (entrega.situacao() != SituacaoEntrega.PENDENTE) {
            throw new IllegalArgumentException("Esta caixa do mês não está pendente.");
        }
        if (entrega.itens().isEmpty()) {
            throw new IllegalArgumentException("Adicione ao menos um produto antes de confirmar a entrega.");
        }
        String motivo = TextoUtil.limitar("Caixa do mês " + entrega.competencia() + " — " + entrega.cliente(), 200);
        for (ItemCaixa item : entrega.itens()) {
            int baixou = produtoRepository.movimentarEstoque(item.produtoId(), item.quantidade().negate(),
                    OrigemEstoque.de(OrigemEstoque.Tipo.ASSINATURA, motivo));
            if (baixou == 0) {
                throw new IllegalArgumentException("Estoque insuficiente para " + item.produto()
                        + " (precisa de " + Quantidade.formatar(item.quantidade()) + ").");
            }
        }
        repository.marcarEntregue(entregaId, funcionarioId);
        repository.registrarEvento(entrega.assinaturaId(), TipoEvento.CAIXA_ENTREGUE,
                "Caixa do mês " + entrega.competencia() + " entregue (" + entrega.itens().size()
                        + " item(ns) baixado(s) do estoque).", funcionarioId);
        return buscarEntrega(entregaId);
    }

    @Transactional
    public Entrega estornarEntrega(int entregaId, int funcionarioId) {
        repository.travarEntrega(entregaId);
        Entrega entrega = buscarEntrega(entregaId);
        if (entrega.situacao() != SituacaoEntrega.ENTREGUE) {
            throw new IllegalArgumentException("Só uma caixa entregue pode ser estornada.");
        }
        String motivo = TextoUtil.limitar("Estorno caixa do mês " + entrega.competencia() + " — " + entrega.cliente(), 200);
        for (ItemCaixa item : entrega.itens()) {
            produtoRepository.movimentarEstoque(item.produtoId(), item.quantidade(),
                    OrigemEstoque.de(OrigemEstoque.Tipo.ASSINATURA, motivo));
        }
        repository.marcarEntregaPendente(entregaId);
        repository.registrarEvento(entrega.assinaturaId(), TipoEvento.CAIXA_ESTORNADA,
                "Entrega da caixa " + entrega.competencia() + " estornada (itens devolvidos ao estoque).",
                funcionarioId);
        return buscarEntrega(entregaId);
    }

    @Transactional
    public void cancelarEntrega(int entregaId) {
        repository.travarEntrega(entregaId);
        Entrega entrega = buscarEntrega(entregaId);
        if (entrega.situacao() != SituacaoEntrega.PENDENTE) {
            throw new IllegalArgumentException("Só uma caixa pendente pode ser cancelada.");
        }
        repository.cancelarEntrega(entregaId);
    }

    // --- Painel (N305) e Agenda ---

    public Painel painel() {
        gerarCobrancasPendentes();
        sincronizarInadimplencia();
        List<Resumo> todas = repository.listarAssinaturas(null);
        int ativas = 0;
        int pausadas = 0;
        int inadimplentes = 0;
        int canceladasMes = 0;
        YearMonth mesAtual = YearMonth.now();
        BigDecimal mrr = BigDecimal.ZERO;
        for (Resumo a : todas) {
            switch (a.situacao()) {
                case ATIVA -> {
                    ativas++;
                    mrr = mrr.add(a.periodicidade().equivalenteMensal(a.valor()));
                }
                case INADIMPLENTE -> {
                    inadimplentes++;
                    mrr = mrr.add(a.periodicidade().equivalenteMensal(a.valor()));
                }
                case PAUSADA -> pausadas++;
                case CANCELADA -> {
                    if (a.canceladaEm() != null && YearMonth.from(a.canceladaEm()).equals(mesAtual)) {
                        canceladasMes++;
                    }
                }
            }
        }
        int baseChurn = ativas + inadimplentes + canceladasMes;
        BigDecimal taxaChurn = baseChurn == 0 ? Dinheiro.ZERO
                : BigDecimal.valueOf(canceladasMes * 100L).divide(BigDecimal.valueOf(baseChurn), 2, RoundingMode.HALF_UP);
        LocalDate hoje = LocalDate.now();
        return new Painel(Dinheiro.arredondar(mrr), ativas, pausadas, inadimplentes, canceladasMes, taxaChurn,
                repository.valorEmAberto(), repository.valorVencido(),
                repository.entregasPendentesNoMes(mesAtual.atDay(1)),
                repository.resumoPorPlano(), repository.historicoMeses(6),
                repository.proximasRenovacoes(hoje, hoje.plusDays(15)));
    }

    public List<Agenda.Evento> eventosAgenda(LocalDate de, LocalDate ate) {
        return repository.eventosAgenda(de, ate);
    }

    // --- Auxiliares ---

    private Resumo buscarResumo(int id) {
        return repository.buscarAssinatura(id)
                .orElseThrow(() -> new IllegalArgumentException("Assinatura não encontrada."));
    }

    private Entrega buscarEntrega(int id) {
        return repository.buscarEntrega(id)
                .orElseThrow(() -> new IllegalArgumentException("Entrega da caixa do mês não encontrada."));
    }

    private static LocalDate dataDoDia(YearMonth mes, int dia) {
        return mes.atDay(Math.min(dia, mes.lengthOfMonth()));
    }

    private static LocalDate competencia(String mes) {
        if (mes == null || mes.isBlank()) {
            return YearMonth.now().atDay(1);
        }
        LocalDate data = PlanoContaService.mes(mes);
        if (data == null) {
            throw new IllegalArgumentException("Informe o mês no formato AAAA-MM.");
        }
        return data;
    }

    private static String nomePeriodicidade(Periodicidade p) {
        return switch (p) {
            case MENSAL -> "mensal";
            case BIMESTRAL -> "bimestral";
            case TRIMESTRAL -> "trimestral";
            case SEMESTRAL -> "semestral";
            case ANUAL -> "anual";
        };
    }
}
