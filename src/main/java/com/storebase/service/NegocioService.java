package com.storebase.service;

import com.storebase.model.Agenda;
import com.storebase.model.CentralAvisos.Novo;
import com.storebase.model.CentralAvisos.Tipo;
import com.storebase.model.ContaPagar;
import com.storebase.model.Negocio.Consumo;
import com.storebase.model.Negocio.ContaLivre;
import com.storebase.model.Negocio.DataComercial;
import com.storebase.model.Negocio.Leitura;
import com.storebase.model.Negocio.Marco;
import com.storebase.model.Negocio.NovaLeitura;
import com.storebase.model.Negocio.Regra;
import com.storebase.model.Negocio.Resultado;
import com.storebase.model.Negocio.TipoMarco;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.repository.AgendaRepository;
import com.storebase.repository.CentralAvisoRepository;
import com.storebase.repository.NegocioRepository;
import com.storebase.repository.QuadroRepository;
import com.storebase.security.Tela;
import com.storebase.util.Dinheiro;
import com.storebase.util.Permissao;
import com.storebase.util.TextoUtil;
import com.storebase.util.UsuarioAtual;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;

/** Contas de consumo, marcos do negocio e datas comerciais. */
@Service
public class NegocioService {

    private static final DateTimeFormatter MES = DateTimeFormatter.ofPattern("MM/yyyy");
    private static final DateTimeFormatter DIA_MES = DateTimeFormatter.ofPattern("dd/MM");

    @Autowired
    private NegocioRepository repository;
    @Autowired
    private ContaPagarService contas;
    @Autowired
    private AgendaRepository agendaRepository;
    @Autowired
    private QuadroRepository quadroRepository;
    @Autowired
    private CentralAvisoRepository avisos;
    @Autowired
    private AuditoriaService auditoria;

    // --- consumo ---

    public List<Consumo> consumos() {
        return repository.consumos();
    }

    public List<ContaLivre> contasLivres() {
        Permissao.exigir(Tela.CONTAS_PAGAR);
        return repository.contasLivres();
    }

    @Transactional
    public int cadastrarConsumo(Consumo dados) {
        int id = repository.inserirConsumo(nomeDeConsumo(dados), unidade(dados), limite(dados.limiteValor()),
                limite(dados.limiteConsumo()));
        auditoria.registrarCadastro(Entidade.CONSUMO_CONTA, id);
        return id;
    }

    @Transactional
    public void atualizarConsumo(int id, Consumo dados) {
        buscarConsumo(id);
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.CONSUMO_CONTA, id);
        repository.atualizarConsumo(id, nomeDeConsumo(dados), unidade(dados), limite(dados.limiteValor()),
                limite(dados.limiteConsumo()), dados.ativa());
        auditoria.registrar(antes);
    }

    /** O valor entra no contas a pagar uma vez so: ou liga a conta que ja existe, ou lanca uma nova. */
    @Transactional
    public int lancar(int consumoId, NovaLeitura dados) {
        Consumo consumo = buscarConsumo(consumoId);
        LocalDate competencia;
        try {
            competencia = YearMonth.parse(dados.competencia() == null ? "" : dados.competencia()).atDay(1);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Informe o mês da conta.");
        }
        if (repository.temLeitura(consumoId, competencia)) {
            throw new IllegalArgumentException("Esse mês já foi lançado. Exclua o lançamento para refazer.");
        }
        BigDecimal quantidade = dados.consumo() == null ? null : dados.consumo().setScale(3, RoundingMode.HALF_UP);
        if (quantidade != null && quantidade.signum() < 0) {
            throw new IllegalArgumentException("O consumo não pode ser negativo.");
        }
        BigDecimal valor = dados.valor() == null ? null : Dinheiro.arredondar(dados.valor());
        Integer contaId = dados.contaPagarId();
        if (contaId != null) {
            Permissao.exigir(Tela.CONTAS_PAGAR);
            valor = repository.valorDaContaLivre(contaId).orElseThrow(() -> new IllegalArgumentException(
                    "Essa conta não existe, foi cancelada ou já está ligada a um consumo."));
        }
        if (valor == null || valor.signum() <= 0) {
            throw new IllegalArgumentException("Informe o valor da conta.");
        }
        if (contaId == null && dados.vencimento() != null) {
            Permissao.exigir(Tela.CONTAS_PAGAR);
            contaId = contas.cadastrar(new ContaPagar.Nova(null, consumo.nome() + " " + competencia.format(MES), valor,
                    1, dados.vencimento(), 30, null, YearMonth.from(competencia).toString()), UsuarioAtual.id());
        }
        int id = repository.inserirLeitura(consumoId, competencia, valor, quantidade, contaId,
                TextoUtil.limitar(dados.observacao(), 200));
        auditoria.registrarCadastro(Entidade.CONSUMO_LEITURA, id);
        return id;
    }

    /** A conta a pagar ligada continua: ela se cancela na tela dela. */
    @Transactional
    public void excluirLeitura(int id) {
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.CONSUMO_LEITURA, id);
        repository.excluirLeitura(id);
        auditoria.registrar(antes);
    }

    /** O ultimo mes de cada conta que passou do limite. */
    public List<Novo> avisosDeConsumo() {
        List<Novo> novos = new ArrayList<>();
        for (Consumo c : repository.consumos()) {
            if (!c.ativa() || c.leituras().isEmpty()) {
                continue;
            }
            Leitura l = c.leituras().get(0);
            String mes = l.competencia().format(MES);
            if (c.limiteValor() != null && l.valor().compareTo(c.limiteValor()) > 0) {
                novos.add(new Novo(Tipo.CONSUMO, l.id() + ":valor", c.nome() + " de " + mes + " passou do limite: "
                        + CentralAvisoService.reais(l.valor()), "O limite é "
                        + CentralAvisoService.reais(c.limiteValor()) + "."));
            }
            if (c.limiteConsumo() != null && l.consumo() != null && l.consumo().compareTo(c.limiteConsumo()) > 0) {
                novos.add(new Novo(Tipo.CONSUMO, l.id() + ":consumo", c.nome() + " de " + mes
                        + " passou do consumo limite: " + numero(l.consumo()) + " " + c.unidade(),
                        "O limite é " + numero(c.limiteConsumo()) + " " + c.unidade() + "."));
            }
        }
        return novos;
    }

    private static String numero(BigDecimal valor) {
        return valor.stripTrailingZeros().toPlainString().replace('.', ',');
    }

    private Consumo buscarConsumo(int id) {
        return repository.consumo(id).orElseThrow(() -> new IllegalArgumentException("Conta não encontrada."));
    }

    private static String nomeDeConsumo(Consumo c) {
        String nome = TextoUtil.limitar(c.nome(), 60);
        if (nome == null) {
            throw new IllegalArgumentException("Informe o nome, como Luz ou Água.");
        }
        return nome;
    }

    private static String unidade(Consumo c) {
        String unidade = TextoUtil.limitar(c.unidade(), 10);
        return unidade == null ? "" : unidade;
    }

    private static BigDecimal limite(BigDecimal valor) {
        return valor == null || valor.signum() <= 0 ? null : valor;
    }

    // --- marcos ---

    public List<Marco> marcos() {
        return repository.marcos().stream().map(m -> m.tipo() == TipoMarco.DATA ? m
                : new Marco(m.id(), m.nome(), m.tipo(), m.alvo(), null, m.atingidoEm(),
                repository.medir(m.tipo()))).toList();
    }

    @Transactional
    public int cadastrarMarco(Marco dados) {
        String nome = TextoUtil.limitar(dados.nome(), 100);
        if (nome == null || dados.tipo() == null) {
            throw new IllegalArgumentException("Informe o nome e o que o marco mede.");
        }
        BigDecimal alvo = null;
        if (dados.tipo() == TipoMarco.DATA) {
            if (dados.data() == null) {
                throw new IllegalArgumentException("Informe a data do marco.");
            }
        } else {
            alvo = dados.alvo();
            if (alvo == null || alvo.signum() <= 0) {
                throw new IllegalArgumentException("Informe a meta, maior que zero.");
            }
        }
        int id = repository.inserirMarco(nome, dados.tipo(), alvo,
                dados.tipo() == TipoMarco.DATA ? dados.data() : null);
        auditoria.registrarCadastro(Entidade.MARCO, id);
        conferirMarcos(LocalDate.now());
        return id;
    }

    @Transactional
    public void excluirMarco(int id) {
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.MARCO, id);
        repository.excluirMarco(id);
        auditoria.registrar(antes);
    }

    /** Cada marco avisa uma vez, quando e alcancado. */
    @Transactional
    public void conferirMarcos(LocalDate hoje) {
        for (Marco m : marcos()) {
            if (m.atingidoEm() != null) {
                continue;
            }
            boolean atingido = m.tipo() == TipoMarco.DATA ? !m.data().isAfter(hoje) : m.atual().compareTo(m.alvo()) >= 0;
            if (atingido) {
                repository.atingir(m.id(), hoje);
                avisos.gravar(new Novo(Tipo.MARCO, String.valueOf(m.id()), "Marco alcançado: " + m.nome(), null));
            }
        }
    }

    // --- datas comerciais ---

    public List<DataComercial> datas() {
        LocalDate hoje = LocalDate.now();
        return repository.datas().stream().map(d -> completar(d, hoje)).sorted(
                java.util.Comparator.comparing(DataComercial::proxima)).toList();
    }

    private DataComercial completar(DataComercial d, LocalDate hoje) {
        LocalDate proxima = proxima(d, hoje);
        LocalDate passada = no(d, proxima.getYear() - 1);
        LocalDate antes = no(d, proxima.getYear() - 2);
        NegocioRepository.Vendas vendas = repository.vendas(passada.minusDays(d.janela() - 1L), passada);
        NegocioRepository.Vendas anteriores = repository.vendas(antes.minusDays(d.janela() - 1L), antes);
        Resultado ultima = vendas.quantidade() == 0 && anteriores.quantidade() == 0 ? null
                : new Resultado(passada, vendas.quantidade(), vendas.total(), anteriores.quantidade(),
                anteriores.total());
        return new DataComercial(d.id(), d.nome(), d.regra(), d.dia(), d.mes(), d.antecedencia(), d.janela(),
                d.checklist(), d.ligada(), d.responsavelId(), proxima,
                repository.preparo(d.id(), proxima.getYear()).map(NegocioRepository.Preparo::tarefaId).orElse(null),
                ultima);
    }

    static LocalDate proxima(DataComercial d, LocalDate hoje) {
        LocalDate esteAno = no(d, hoje.getYear());
        return esteAno.isBefore(hoje) ? no(d, hoje.getYear() + 1) : esteAno;
    }

    static LocalDate no(DataComercial d, int ano) {
        return switch (d.regra()) {
            case FIXA -> LocalDate.of(ano, d.mes(), Math.min(d.dia(), YearMonth.of(ano, d.mes()).lengthOfMonth()));
            case MAES -> domingo(ano, 5);
            case PAIS -> domingo(ano, 8);
            case PASCOA -> pascoa(ano);
            case BLACK_FRIDAY -> LocalDate.of(ano, 11, 1)
                    .with(TemporalAdjusters.dayOfWeekInMonth(4, DayOfWeek.THURSDAY)).plusDays(1);
        };
    }

    private static LocalDate domingo(int ano, int mes) {
        return LocalDate.of(ano, mes, 1).with(TemporalAdjusters.dayOfWeekInMonth(2, DayOfWeek.SUNDAY));
    }

    /** Domingo de Pascoa no calendario gregoriano (algoritmo de Meeus/Jones/Butcher). */
    static LocalDate pascoa(int ano) {
        int a = ano % 19;
        int b = ano / 100;
        int c = ano % 100;
        int h = (19 * a + b - b / 4 - (b - (b + 8) / 25 + 1) / 3 + 15) % 30;
        int l = (32 + 2 * (b % 4) + 2 * (c / 4) - h - c % 4) % 7;
        int m = (a + 11 * h + 22 * l) / 451;
        return LocalDate.of(ano, (h + l - 7 * m + 114) / 31, (h + l - 7 * m + 114) % 31 + 1);
    }

    @Transactional
    public int cadastrarData(DataComercial dados) {
        int id = repository.inserirData(conferir(dados, null));
        auditoria.registrarCadastro(Entidade.DATA_COMERCIAL, id);
        return id;
    }

    @Transactional
    public void atualizarData(int id, DataComercial dados) {
        DataComercial atual = buscarData(id);
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.DATA_COMERCIAL, id);
        repository.atualizarData(id, conferir(dados, atual));
        auditoria.registrar(antes);
    }

    @Transactional
    public void excluirData(int id) {
        buscarData(id);
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.DATA_COMERCIAL, id);
        repository.excluirData(id);
        auditoria.registrar(antes);
    }

    private DataComercial buscarData(int id) {
        return repository.datas().stream().filter(d -> d.id() == id).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Data não encontrada."));
    }

    /** As datas prontas guardam a regra delas; as criadas pela loja tem dia e mes. */
    private DataComercial conferir(DataComercial d, DataComercial atual) {
        String nome = TextoUtil.limitar(d.nome(), 80);
        Regra regra = atual == null ? Regra.FIXA : atual.regra();
        if (nome == null) {
            throw new IllegalArgumentException("Informe o nome da data.");
        }
        if (regra == Regra.FIXA && (d.dia() == null || d.mes() == null || d.mes() < 1 || d.mes() > 12
                || d.dia() < 1 || d.dia() > YearMonth.of(2024, d.mes()).lengthOfMonth())) {
            throw new IllegalArgumentException("Informe um dia e um mês que existam.");
        }
        if (d.antecedencia() < 0 || d.antecedencia() > 180 || d.janela() < 1 || d.janela() > 90) {
            throw new IllegalArgumentException("A antecedência vai até 180 dias e o período de vendas até 90.");
        }
        if (d.checklist() != null && d.checklist().lines().anyMatch(item -> item.strip().length() > 200)) {
            throw new IllegalArgumentException("Cada item do que preparar vai até 200 caracteres.");
        }
        boolean repetida = repository.datas().stream()
                .anyMatch(x -> x.nome().equalsIgnoreCase(nome) && (atual == null || x.id() != atual.id()));
        if (repetida) {
            throw new IllegalArgumentException("Já existe uma data com esse nome.");
        }
        // Quem liga a data e quem recebe a tarefa de preparo.
        Integer responsavel = !d.ligada() ? null
                : atual != null && atual.ligada() ? atual.responsavelId() : (Integer) UsuarioAtual.id();
        return new DataComercial(0, nome, regra, regra == Regra.FIXA ? d.dia() : null,
                regra == Regra.FIXA ? d.mes() : null, d.antecedencia(), d.janela(),
                TextoUtil.limitar(d.checklist(), 1000), d.ligada(), responsavel, null, null, null);
    }

    /** Cria a tarefa de preparo da proxima ocorrencia, com o checklist, na Agenda e no Quadro. */
    @Transactional
    public int preparar(int id) {
        DataComercial d = buscarData(id);
        LocalDate dia = proxima(d, LocalDate.now());
        if (repository.preparo(d.id(), dia.getYear()).map(NegocioRepository.Preparo::tarefaId).isPresent()) {
            throw new IllegalArgumentException("A tarefa de preparo já foi criada.");
        }
        return criarPreparo(d, dia, UsuarioAtual.id(), UsuarioAtual.id());
    }

    private int criarPreparo(DataComercial d, LocalDate dia, int responsavel, int autor) {
        int tarefa = agendaRepository.inserir(new Agenda.Tarefa(0, "Preparar: " + d.nome() + " ("
                + dia.format(DIA_MES) + ")", null, responsavel, null, autor, null, dia, null, null, null, null, null,
                null, null), autor);
        if (d.checklist() != null) {
            d.checklist().lines().map(String::strip).filter(item -> !item.isEmpty())
                    .forEach(item -> quadroRepository.inserirItem(tarefa, TextoUtil.limitar(item, 200)));
        }
        repository.gravarPreparo(d.id(), dia.getYear(), tarefa);
        return tarefa;
    }

    /** Uma vez por ano por data: se a tarefa for apagada, nao volta sozinha. */
    @Transactional
    public void prepararDatas(LocalDate hoje) {
        for (DataComercial d : repository.datas()) {
            if (!d.ligada() || d.responsavelId() == null) {
                continue;
            }
            LocalDate dia = proxima(d, hoje);
            if (!hoje.isBefore(dia.minusDays(d.antecedencia())) && repository.preparo(d.id(), dia.getYear()).isEmpty()) {
                criarPreparo(d, dia, d.responsavelId(), d.responsavelId());
            }
        }
    }

    public List<Novo> avisosDeDatas(LocalDate hoje) {
        List<Novo> novos = new ArrayList<>();
        for (DataComercial d : repository.datas()) {
            if (!d.ligada()) {
                continue;
            }
            LocalDate dia = proxima(d, hoje);
            long faltam = ChronoUnit.DAYS.between(hoje, dia);
            if (faltam <= d.antecedencia()) {
                novos.add(new Novo(Tipo.DATA_COMERCIAL, d.id() + ":" + dia.getYear(), d.nome() + " em "
                        + dia.format(DIA_MES) + (faltam == 0 ? " (é hoje)" : faltam == 1 ? " (falta 1 dia)"
                        : " (faltam " + faltam + " dias)"), null));
            }
        }
        return novos;
    }
}
