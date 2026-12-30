package com.storebase.service;

import com.storebase.model.EntregaFrota;
import com.storebase.model.EntregaFrota.*;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.model.SaidaVeiculo;
import com.storebase.repository.EntregaFrotaRepository;
import com.storebase.repository.SaidaVeiculoRepository;
import com.storebase.util.UsuarioAtual;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

@Service
public class EntregaFrotaService {
    private final EntregaFrotaRepository repository;
    private final SaidaVeiculoRepository saidas;
    private final EmpresaService empresas;
    private final AuditoriaService auditoria;

    public EntregaFrotaService(EntregaFrotaRepository repository, SaidaVeiculoRepository saidas,
                               EmpresaService empresas, AuditoriaService auditoria) {
        this.repository = repository;
        this.saidas = saidas;
        this.empresas = empresas;
        this.auditoria = auditoria;
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Painel painel(LocalDate inicio, LocalDate fim) {
        empresas.conferirFrota();
        if (inicio == null || fim == null || inicio.isAfter(fim)) throw new IllegalArgumentException("Confira o período.");
        return resumir(repository.painel(inicio, fim), LocalDate.now());
    }

    @Transactional(readOnly = true)
    public List<Viagem> viagens() {
        empresas.conferirFrota();
        return repository.viagens();
    }

    @Transactional(readOnly = true)
    public Venda venda(int id) {
        empresas.conferirFrota();
        Venda v = conferirVenda(id, false);
        if (repository.temEntrega(id)) throw new IllegalArgumentException("Esta venda já tem uma entrega não cancelada.");
        return v;
    }

    @Transactional(readOnly = true)
    public List<Evento> historico(int id) {
        empresas.conferirFrota();
        buscar(id, false);
        return repository.historico(id);
    }

    @Transactional
    public EntregaFrota registrar(Entrada entrada) {
        empresas.conferirFrota();
        Entrada e = validar(entrada);
        if (e.pedidoId() != null) {
            conferirVenda(e.pedidoId(), true);
            if (repository.temEntrega(e.pedidoId())) throw new IllegalArgumentException("Esta venda já tem uma entrega não cancelada.");
        }
        int id = repository.inserir(e, UsuarioAtual.id());
        auditoria.registrarCadastro(Entidade.ENTREGA_FROTA, id);
        return evento(id, Acao.CADASTRO, null);
    }

    @Transactional
    public EntregaFrota programar(int id, Entrada entrada) {
        empresas.conferirFrota();
        Entrada e = validar(entrada);
        EntregaFrota atual = buscarRevisao(id, e.revisao());
        if (!Objects.equals(atual.pedidoId(), e.pedidoId()))
            throw new IllegalArgumentException("O vínculo com a venda não pode ser alterado.");
        if (atual.situacao() != Situacao.PROGRAMADA && atual.situacao() != Situacao.FALHA)
            throw new IllegalArgumentException("Só é possível programar entregas pendentes ou com tentativa sem sucesso.");
        conferirVenda(atual.pedidoId(), true);
        var antes = auditoria.fotografar(Entidade.ENTREGA_FROTA, id);
        repository.programar(id, e);
        auditoria.registrar(antes);
        return evento(id, atual.situacao() == Situacao.FALHA ? Acao.REPROGRAMACAO : Acao.EDICAO, null);
    }

    @Transactional
    public EntregaFrota despachar(int id, Despacho d) {
        empresas.conferirFrota();
        if (d == null || d.saidaId() == null) throw new IllegalArgumentException("Escolha uma saída em viagem.");
        EntregaFrota atual = buscarRevisao(id, d.revisao());
        if (atual.situacao() != Situacao.PROGRAMADA) throw new IllegalArgumentException("Programe a entrega antes de despachar.");
        conferirVenda(atual.pedidoId(), true);
        conferirViagem(d.saidaId());
        return mudar(atual, Situacao.EM_ROTA, d.saidaId(), null, null, Acao.DESPACHO);
    }

    @Transactional
    public EntregaFrota concluir(int id, Registro r) {
        empresas.conferirFrota();
        EntregaFrota atual = buscarRevisao(id, r == null ? null : r.revisao());
        exigirEmRota(atual);
        String recebedor = texto(r.detalhe(), 150, "Quem recebeu", true);
        conferirVenda(atual.pedidoId(), true);
        conferirViagem(atual.saidaId());
        return mudar(atual, Situacao.ENTREGUE, atual.saidaId(), recebedor, null, Acao.RECEBIMENTO);
    }

    @Transactional
    public EntregaFrota falhar(int id, Registro r) {
        empresas.conferirFrota();
        EntregaFrota atual = buscarRevisao(id, r == null ? null : r.revisao());
        exigirEmRota(atual);
        String motivo = texto(r.detalhe(), 250, "Motivo da tentativa sem sucesso", true);
        conferirViagem(atual.saidaId());
        return mudar(atual, Situacao.FALHA, atual.saidaId(), null, motivo, Acao.TENTATIVA);
    }

    @Transactional
    public EntregaFrota cancelar(int id, Registro r) {
        empresas.conferirFrota();
        EntregaFrota atual = buscarRevisao(id, r == null ? null : r.revisao());
        if (atual.situacao() == Situacao.ENTREGUE || atual.situacao() == Situacao.CANCELADA)
            throw new IllegalArgumentException("A entrega já foi encerrada.");
        String motivo = texto(r.detalhe(), 250, "Motivo do cancelamento", true);
        if (atual.situacao() == Situacao.EM_ROTA) conferirViagem(atual.saidaId());
        return mudar(atual, Situacao.CANCELADA, atual.saidaId(), null, motivo, Acao.CANCELAMENTO);
    }

    private EntregaFrota mudar(EntregaFrota atual, Situacao s, Integer saidaId, String recebidaPor, String motivo, Acao a) {
        var antes = auditoria.fotografar(Entidade.ENTREGA_FROTA, atual.id());
        repository.mudarSituacao(atual.id(), s, saidaId, recebidaPor, motivo);
        auditoria.registrar(antes);
        return evento(atual.id(), a, recebidaPor != null ? recebidaPor : motivo);
    }

    private EntregaFrota evento(int id, Acao acao, String detalhe) {
        EntregaFrota e = buscar(id, false);
        repository.evento(e, acao, detalhe, UsuarioAtual.id());
        return e;
    }

    private EntregaFrota buscar(int id, boolean travar) {
        return repository.buscar(id, travar).orElseThrow(() -> new IllegalArgumentException("Entrega não encontrada."));
    }

    private EntregaFrota buscarRevisao(int id, Integer revisao) {
        EntregaFrota atual = buscar(id, true);
        if (!Objects.equals(atual.revisao(), revisao))
            throw new IllegalArgumentException("A entrega mudou. Atualize a lista antes de alterar novamente.");
        return atual;
    }

    private Venda conferirVenda(Integer id, boolean travar) {
        return id == null ? null : repository.venda(id, travar)
                .orElseThrow(() -> new IllegalArgumentException("Venda não encontrada ou cancelada."));
    }

    private void conferirViagem(int id) {
        if (saidas.buscar(id, true).filter(s -> s.situacao() == SaidaVeiculo.Situacao.EM_VIAGEM).isEmpty())
            throw new IllegalArgumentException("Selecione uma saída que ainda esteja em viagem.");
    }

    private static void exigirEmRota(EntregaFrota e) {
        if (e.situacao() != Situacao.EM_ROTA) throw new IllegalArgumentException("A entrega precisa estar em rota.");
    }

    static Entrada validar(Entrada e) {
        if (e == null || e.previsao() == null || (e.pedidoId() != null && e.pedidoId() <= 0))
            throw new IllegalArgumentException("Confira a venda e a data prevista.");
        return new Entrada(e.pedidoId(), texto(e.destinatario(), 255, "Destinatário", true),
                texto(e.endereco(), 500, "Endereço", true), e.previsao(),
                texto(e.observacoes(), 500, "Observações", false), e.revisao());
    }

    private static String texto(String valor, int limite, String nome, boolean obrigatorio) {
        String s = valor == null ? "" : valor.strip();
        if (s.length() > limite || (obrigatorio && s.isEmpty())) throw new IllegalArgumentException("Confira o campo " + nome + ".");
        return s.isEmpty() ? null : s;
    }

    static Painel resumir(List<EntregaFrota> registros, LocalDate hoje) {
        var itens = registros.stream().map(e -> new Item(e, e.situacao() != Situacao.ENTREGUE
                && e.situacao() != Situacao.CANCELADA && e.previsao().isBefore(hoje))).toList();
        return new Painel(itens, new Resumo(contar(registros, Situacao.PROGRAMADA), contar(registros, Situacao.EM_ROTA),
                contar(registros, Situacao.ENTREGUE), contar(registros, Situacao.FALHA),
                contar(registros, Situacao.CANCELADA), itens.stream().filter(Item::atrasada).count()));
    }

    private static long contar(List<EntregaFrota> registros, Situacao s) {
        return registros.stream().filter(e -> e.situacao() == s).count();
    }
}
