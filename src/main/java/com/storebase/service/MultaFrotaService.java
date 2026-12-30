package com.storebase.service;

import com.storebase.model.MultaFrota;
import com.storebase.model.MultaFrota.*;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.repository.MultaFrotaRepository;
import com.storebase.util.UsuarioAtual;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

@Service
public class MultaFrotaService {
    private final MultaFrotaRepository repository;
    private final EmpresaService empresas;
    private final AuditoriaService auditoria;

    public MultaFrotaService(MultaFrotaRepository repository, EmpresaService empresas, AuditoriaService auditoria) {
        this.repository = repository;
        this.empresas = empresas;
        this.auditoria = auditoria;
    }

    public Opcoes opcoes() {
        empresas.conferirFrota();
        return repository.opcoes();
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Painel painel(Integer veiculo, LocalDate inicio, LocalDate fim) {
        empresas.conferirFrota();
        if (inicio == null || fim == null || inicio.isAfter(fim)) throw new IllegalArgumentException("Confira o período.");
        if (veiculo != null && !repository.existeVeiculo(veiculo)) throw new IllegalArgumentException("Veículo não encontrado.");
        return resumir(repository.painel(veiculo, inicio, fim), LocalDate.now());
    }

    @Transactional(readOnly = true)
    public List<Evento> historico(int id) {
        empresas.conferirFrota();
        buscar(id, false);
        return repository.historico(id);
    }

    @Transactional
    public MultaFrota cadastrar(Entrada entrada) {
        empresas.conferirFrota();
        Entrada e = validar(entrada, LocalDate.now());
        conferirVinculos(e);
        int id;
        try { id = repository.inserir(e, UsuarioAtual.id()); }
        catch (DuplicateKeyException ex) { throw duplicada(); }
        auditoria.registrarCadastro(Entidade.MULTA_FROTA, id);
        repository.evento(id, Acao.CADASTRADA, Situacao.PENDENTE, LocalDate.now(), null, UsuarioAtual.id());
        return buscar(id, false);
    }

    @Transactional
    public MultaFrota atualizar(int id, Entrada entrada) {
        empresas.conferirFrota();
        Entrada e = validar(entrada, LocalDate.now());
        MultaFrota atual = buscar(id, true);
        conferirRevisao(atual, e.revisao());
        if (!aberta(atual.situacao()) || atual.veiculoId() != e.veiculoId())
            throw new IllegalArgumentException("Não é possível editar uma multa resolvida ou trocar seu veículo.");
        // Depois do primeiro protocolo, a data da infração não pode ser deslocada, preservando a cronologia dos atos.
        if (repository.historico(id).stream().anyMatch(h -> h.acao() == Acao.CONTESTADA || h.acao() == Acao.RETORNOU_PENDENCIA)
                && (!atual.dataInfracao().equals(e.dataInfracao()) || !atual.autoInfracao().equals(e.autoInfracao())
                        || !atual.orgao().equalsIgnoreCase(e.orgao())))
            throw new IllegalArgumentException("O órgão, o auto e a data da infração não podem mudar após registrar uma contestação.");
        conferirVinculos(e);
        var antes = auditoria.fotografar(Entidade.MULTA_FROTA, id);
        try { repository.atualizar(id, e); }
        catch (DuplicateKeyException ex) { throw duplicada(); }
        auditoria.registrar(antes);
        repository.evento(id, Acao.EDITADA, atual.situacao(), LocalDate.now(), null, UsuarioAtual.id());
        return buscar(id, false);
    }

    @Transactional
    public MultaFrota andamento(int id, Andamento pedido) {
        empresas.conferirFrota();
        MultaFrota atual = buscar(id, true);
        conferirRevisao(atual, pedido == null ? null : pedido.revisao());
        Andamento a = validarAndamento(atual, pedido, LocalDate.now());
        if (repository.historico(id).stream().filter(h -> h.acao() != Acao.CADASTRADA && h.acao() != Acao.EDITADA)
                .anyMatch(h -> h.dataEvento().isAfter(a.data())))
            throw new IllegalArgumentException("A data do andamento não pode ser anterior à de um andamento já registrado.");
        var antes = auditoria.fotografar(Entidade.MULTA_FROTA, id);
        Situacao nova = switch (a.acao()) {
            case CONTESTADA -> Situacao.EM_CONTESTACAO;
            case RETORNOU_PENDENCIA -> Situacao.PENDENTE;
            case PAGAMENTO_REGISTRADO -> Situacao.PAGA;
            case ANULADA -> Situacao.ANULADA;
            case ARQUIVADA, DESARQUIVADA -> atual.situacao();
            default -> throw new IllegalArgumentException("Ação inválida.");
        };
        if (a.acao() == Acao.ARQUIVADA || a.acao() == Acao.DESARQUIVADA) {
            repository.arquivar(id, a.acao() == Acao.ARQUIVADA);
        } else {
            repository.mudarSituacao(id, nova, aberta(nova) ? null : a.data(), a.valorPago(), a.referenciaPagamento());
        }
        auditoria.registrar(antes);
        repository.evento(id, a.acao(), nova, a.data(), a.detalhe(), UsuarioAtual.id());
        return buscar(id, false);
    }

    private void conferirVinculos(Entrada e) {
        // Veículos e condutores inativos também podem receber autuações antigas.
        if (!repository.existeVeiculo(e.veiculoId())) throw new IllegalArgumentException("Veículo não encontrado.");
        if (e.motoristaId() != null && !repository.existeMotorista(e.motoristaId()))
            throw new IllegalArgumentException("Motorista não encontrado.");
    }

    private MultaFrota buscar(int id, boolean travar) {
        return repository.buscar(id, travar).orElseThrow(() -> new IllegalArgumentException("Multa não encontrada."));
    }

    private static void conferirRevisao(MultaFrota atual, Integer revisao) {
        if (!Objects.equals(atual.revisao(), revisao))
            throw new IllegalArgumentException("A multa mudou. Atualize a lista antes de editar novamente.");
    }

    private static IllegalArgumentException duplicada() {
        return new IllegalArgumentException("Já existe uma multa com esse órgão e número de auto de infração.");
    }

    static boolean aberta(Situacao s) { return s == Situacao.PENDENTE || s == Situacao.EM_CONTESTACAO; }

    static Entrada validar(Entrada e, LocalDate hoje) {
        if (e == null || e.veiculoId() == null || e.veiculoId() <= 0 ||
                e.motoristaId() != null && e.motoristaId() <= 0 || e.dataInfracao() == null ||
                e.dataInfracao().isAfter(hoje)) throw new IllegalArgumentException("Confira veículo, motorista e data da infração.");
        if (anterior(e.dataNotificacao(), e.dataInfracao()) || e.dataNotificacao() != null && e.dataNotificacao().isAfter(hoje)
                || anterior(e.prazoDefesa(), e.dataInfracao()) || anterior(e.vencimentoPagamento(), e.dataInfracao()))
            throw new IllegalArgumentException("Confira a notificação e os prazos informados.");
        if (e.pontos() != null && (e.pontos() < 0 || e.pontos() > 99))
            throw new IllegalArgumentException("Informe os pontos declarados entre 0 e 99.");
        return new Entrada(e.veiculoId(), e.motoristaId(), texto(e.orgao() == null ? null : e.orgao().toUpperCase(Locale.ROOT), 100, "Órgão", true),
                texto(e.autoInfracao() == null ? null : e.autoInfracao().toUpperCase(Locale.ROOT), 60, "Auto de infração", true),
                texto(e.codigoInfracao(), 30, "Código da infração", false), texto(e.descricao(), 250, "Descrição", true),
                texto(e.localInfracao(), 180, "Local", false), e.dataInfracao(), e.dataNotificacao(), e.prazoDefesa(),
                e.vencimentoPagamento(), valor(e.valor()), e.pontos(), texto(e.observacoes(), 500, "Observações", false), e.revisao());
    }

    static Andamento validarAndamento(MultaFrota m, Andamento a, LocalDate hoje) {
        if (a == null || a.acao() == null || a.data() == null || a.data().isAfter(hoje) || a.data().isBefore(m.dataInfracao()))
            throw new IllegalArgumentException("Informe a ação e a data do ocorrido, sem datas futuras.");
        boolean arquivada = m.arquivadaEm() != null;
        boolean permitida = switch (a.acao()) {
            case CONTESTADA -> m.situacao() == Situacao.PENDENTE;
            case RETORNOU_PENDENCIA -> m.situacao() == Situacao.EM_CONTESTACAO;
            case PAGAMENTO_REGISTRADO, ANULADA -> aberta(m.situacao());
            case ARQUIVADA -> !aberta(m.situacao()) && !arquivada;
            case DESARQUIVADA -> !aberta(m.situacao()) && arquivada;
            case CADASTRADA, EDITADA -> false;
        };
        if (!permitida) throw new IllegalArgumentException("Ação incompatível com a situação da multa.");
        boolean pagamento = a.acao() == Acao.PAGAMENTO_REGISTRADO;
        if (!pagamento && (a.valorPago() != null || a.referenciaPagamento() != null))
            throw new IllegalArgumentException("Dados de pagamento são permitidos somente no registro de pagamento.");
        if (m.dataResolucao() != null && a.data().isBefore(m.dataResolucao()))
            throw new IllegalArgumentException("A data do arquivamento não pode anteceder a resolução.");
        return new Andamento(a.acao(), a.data(), texto(a.detalhe(), 500, "Motivo ou observação", !pagamento),
                pagamento ? valor(a.valorPago()) : null, texto(a.referenciaPagamento(), 120, "Comprovante", false), a.revisao());
    }

    private static boolean anterior(LocalDate data, LocalDate referencia) { return data != null && data.isBefore(referencia); }

    private static BigDecimal valor(BigDecimal v) {
        if (v == null || v.signum() <= 0 || v.compareTo(new BigDecimal("999999999999.99")) > 0 || v.stripTrailingZeros().scale() > 2)
            throw new IllegalArgumentException("Informe um valor positivo com até duas casas decimais.");
        return v.setScale(2);
    }

    private static String texto(String v, int limite, String nome, boolean obrigatorio) {
        String s = v == null ? "" : v.strip();
        if (s.length() > limite || obrigatorio && s.isEmpty()) throw new IllegalArgumentException("Confira o campo " + nome + ".");
        return s.isEmpty() ? null : s;
    }

    static Prazo prazo(LocalDate data, boolean pendente, LocalDate hoje) {
        if (!pendente) return Prazo.ENCERRADO;
        if (data == null) return Prazo.SEM_DATA;
        if (data.isBefore(hoje)) return Prazo.VENCIDO;
        return data.isAfter(hoje.plusDays(7)) ? Prazo.NO_PRAZO : Prazo.PROXIMO;
    }

    static Painel resumir(List<MultaFrota> multas, LocalDate hoje) {
        List<Item> itens = multas.stream().map(m -> new Item(m, prazo(m.prazoDefesa(), aberta(m.situacao()), hoje),
                prazo(m.vencimentoPagamento(), aberta(m.situacao()), hoje))).toList();
        long vencidos = itens.stream().filter(i -> i.defesa() == Prazo.VENCIDO || i.pagamento() == Prazo.VENCIDO).count();
        long proximos = itens.stream().filter(i -> i.defesa() != Prazo.VENCIDO && i.pagamento() != Prazo.VENCIDO
                && (i.defesa() == Prazo.PROXIMO || i.pagamento() == Prazo.PROXIMO)).count();
        BigDecimal emAberto = multas.stream().filter(m -> aberta(m.situacao())).map(MultaFrota::valor).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal pago = multas.stream().filter(m -> m.situacao() == Situacao.PAGA).map(MultaFrota::valorPago).reduce(BigDecimal.ZERO, BigDecimal::add);
        return new Painel(itens, new Resumo(contar(multas, Situacao.PENDENTE), contar(multas, Situacao.EM_CONTESTACAO),
                vencidos, proximos, contar(multas, Situacao.PAGA), contar(multas, Situacao.ANULADA), emAberto, pago));
    }

    private static long contar(List<MultaFrota> multas, Situacao s) {
        return multas.stream().filter(m -> m.situacao() == s).count();
    }
}
