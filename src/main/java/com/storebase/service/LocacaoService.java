package com.storebase.service;

import com.storebase.model.Locacao;
import com.storebase.model.Locacao.*;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.repository.LocacaoRepository;
import com.storebase.util.UsuarioAtual;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

@Service
public class LocacaoService {
    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2);
    private final LocacaoRepository repo;
    private final EmpresaService empresas;
    private final AuditoriaService auditoria;
    public LocacaoService(LocacaoRepository repo, EmpresaService empresas, AuditoriaService auditoria) {
        this.repo = repo; this.empresas = empresas; this.auditoria = auditoria;
    }

    public List<Item> itens() { empresas.conferirAlugueis(); return repo.itens(); }
    public List<ClienteOpcao> clientes() { empresas.conferirAlugueis(); return repo.clientes(); }

    public List<Disponibilidade> disponibilidade(LocalDate inicio, LocalDate fim) {
        empresas.conferirAlugueis();
        var hoje = LocalDate.now();
        conferirPeriodo(inicio, fim, hoje);
        return repo.disponibilidade(inicio, fim, hoje);
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Painel painel(LocalDate inicio, LocalDate fim) {
        empresas.conferirAlugueis();
        if (inicio == null || fim == null || inicio.isAfter(fim)) throw erro("Confira o período do histórico.");
        return resumir(repo.painel(inicio, fim), LocalDate.now());
    }

    @Transactional(readOnly = true)
    public List<Evento> historico(int id) {
        empresas.conferirAlugueis(); buscar(id, false); return repo.historico(id);
    }

    @Transactional
    public Item cadastrarItem(EntradaItem entrada) {
        empresas.conferirAlugueis();
        var e = validarItem(entrada);
        try {
            int id = repo.inserirItem(e);
            auditoria.registrarCadastro(Entidade.ITEM_LOCACAO, id);
            return item(id, false);
        } catch (DuplicateKeyException ex) { throw erro("Já existe um item com esse código."); }
    }

    @Transactional
    public Item atualizarItem(int id, EntradaItem entrada) {
        empresas.conferirAlugueis();
        var e = validarItem(entrada);
        Item atual = item(id, true);
        conferirRevisao(atual.revisao(), e.revisao());
        if (!atual.codigo().equals(e.codigo())) throw erro("O código do item não pode ser alterado.");
        if (!e.ativo() && repo.temLocacaoAberta(id)) throw erro("Resolva as locações em aberto antes de inativar o item.");
        var antes = auditoria.fotografar(Entidade.ITEM_LOCACAO, id);
        repo.atualizarItem(id, e); auditoria.registrar(antes);
        return item(id, false);
    }

    @Transactional
    public Locacao cadastrar(Entrada e) {
        empresas.conferirAlugueis();
        var hoje = LocalDate.now();
        if (e == null || e.itemId() == null || e.clienteId() == null) throw erro("Informe o item e o cliente.");
        conferirPeriodo(e.inicio(), e.fim(), hoje);
        // Toda mutação de locação ou disponibilidade trava primeiro a unidade física.
        Item item = item(e.itemId(), true);
        if (!item.ativo()) throw erro("Item inativo.");
        ClienteOpcao cliente = repo.cliente(e.clienteId()).orElseThrow(() -> erro("Cliente ativo não encontrado."));
        conferirDisponibilidade(item.id(), 0, e.inicio(), e.fim(), hoje);
        Entrada limpa = new Entrada(e.itemId(), e.clienteId(), e.inicio(), e.fim(), valor(e.caucao(), false),
                texto(e.observacoes(), 500, false, "Observações"));
        int id = repo.inserir(limpa, item, cliente, UsuarioAtual.id());
        auditoria.registrarCadastro(Entidade.LOCACAO, id);
        Locacao criada = buscar(id, false);
        repo.evento(criada, Acao.RESERVADA, limpa.observacoes(), UsuarioAtual.id());
        return criada;
    }

    @Transactional
    public Locacao andamento(int id, Andamento a) {
        empresas.conferirAlugueis();
        var hoje = LocalDate.now();
        if (a == null || a.acao() == null || a.acao() == Acao.RESERVADA) throw erro("Ação inválida.");
        Item item = item(buscar(id, false).itemId(), true);
        Locacao l = buscar(id, true);
        conferirRevisao(l.revisao(), a.revisao());
        String detalhe = texto(a.detalhe(), 500, true, "Motivo ou vistoria");
        if (a.acao() != Acao.DEVOLVIDA && a.valorAdicional() != null) throw erro("Valor adicional somente na devolução.");
        if (a.acao() != Acao.REAGENDADA && a.inicio() != null ||
                a.acao() != Acao.REAGENDADA && a.acao() != Acao.PRORROGADA && a.fim() != null)
            throw erro("Datas incompatíveis com a ação.");
        var antes = auditoria.fotografar(Entidade.LOCACAO, id);
        switch (a.acao()) {
            case REAGENDADA -> {
                exigir(l.situacao() == Situacao.RESERVADA && item.ativo(), "Só uma reserva pode ser reagendada.");
                conferirPeriodo(a.inicio(), a.fim(), hoje);
                conferirDisponibilidade(item.id(), id, a.inicio(), a.fim(), hoje);
                repo.reagendar(id, a.inicio(), a.fim());
            }
            case RETIRADA -> {
                exigir(l.situacao() == Situacao.RESERVADA && item.ativo(), "Só uma reserva de item ativo pode ser retirada.");
                exigir(!hoje.isBefore(l.inicio()) && hoje.isBefore(l.fim()), "Retire durante a vigência ou reagende primeiro.");
                exigir(!item(item.id(), false).ocupado(), "O item ainda não foi devolvido.");
                exigir(repo.cliente(l.clienteId()).isPresent(), "O cliente está inativo.");
                repo.andamento(id, Situacao.RETIRADA, hoje, null, ZERO);
            }
            case PRORROGADA -> {
                exigir(l.situacao() == Situacao.RETIRADA, "Só uma locação retirada pode ser prorrogada.");
                conferirPeriodo(l.inicio(), a.fim(), l.inicio());
                exigir(a.fim().isAfter(l.fim()) && a.fim().isAfter(hoje), "Informe uma nova devolução posterior ao prazo e a hoje.");
                conferirDisponibilidade(item.id(), id, l.inicio(), a.fim(), hoje);
                repo.reagendar(id, l.inicio(), a.fim());
            }
            case DEVOLVIDA -> {
                exigir(l.situacao() == Situacao.RETIRADA, "Só um item retirado pode ser devolvido.");
                repo.andamento(id, Situacao.DEVOLVIDA, l.retiradaEm(), hoje, valor(a.valorAdicional(), false));
            }
            case CANCELADA -> {
                exigir(l.situacao() == Situacao.RESERVADA, "Só uma reserva sem retirada pode ser cancelada.");
                repo.andamento(id, Situacao.CANCELADA, null, hoje, ZERO);
            }
            default -> throw erro("Ação inválida.");
        }
        auditoria.registrar(antes);
        Locacao atualizada = buscar(id, false);
        repo.evento(atualizada, a.acao(), detalhe, UsuarioAtual.id());
        return atualizada;
    }

    private void conferirDisponibilidade(int item, int id, LocalDate inicio, LocalDate fim, LocalDate hoje) {
        exigir(!repo.conflito(item, id, inicio, fim, hoje), "Item reservado nesse período ou ainda em atraso.");
    }
    private Item item(int id, boolean travar) { return repo.item(id, travar).orElseThrow(() -> erro("Item não encontrado.")); }
    private Locacao buscar(int id, boolean travar) { return repo.buscar(id, travar).orElseThrow(() -> erro("Locação não encontrada.")); }
    private static void conferirRevisao(int atual, Integer revisao) {
        exigir(Objects.equals(atual, revisao), "O registro mudou. Atualize a lista antes de tentar novamente.");
    }
    static void conferirPeriodo(LocalDate inicio, LocalDate fim, LocalDate minimo) {
        exigir(inicio != null && fim != null && !inicio.isBefore(minimo) && fim.isAfter(inicio) &&
                ChronoUnit.DAYS.between(inicio, fim) <= 3660 && fim.getYear() <= 9999,
                "Informe um período válido, com devolução posterior ao início e até 3660 diárias.");
    }
    static EntradaItem validarItem(EntradaItem e) {
        if (e == null || e.ativo() == null) throw erro("Preencha os dados do item.");
        String codigo = texto(e.codigo() == null ? null : e.codigo().toUpperCase(Locale.ROOT), 40, true, "Código");
        return new EntradaItem(codigo, texto(e.nome(), 120, true, "Nome"), texto(e.categoria(), 80, false, "Categoria"),
                texto(e.descricao(), 500, false, "Descrição"), valor(e.diaria(), true), e.ativo(), e.revisao());
    }
    static BigDecimal valor(BigDecimal v, boolean positivo) {
        if (v == null && !positivo) return ZERO;
        exigir(v != null && (positivo ? v.signum() > 0 : v.signum() >= 0) &&
                v.compareTo(new BigDecimal("9999999999.99")) <= 0 && v.stripTrailingZeros().scale() <= 2,
                "Informe um valor válido com até duas casas decimais.");
        return v.setScale(2);
    }
    static String texto(String v, int limite, boolean obrigatorio, String nome) {
        String s = v == null ? "" : v.strip();
        exigir(s.length() <= limite && (!obrigatorio || !s.isEmpty()), "Confira o campo " + nome + ".");
        return s.isEmpty() ? null : s;
    }
    static Painel resumir(List<Locacao> lista, LocalDate hoje) {
        var registros = lista.stream().map(l -> new Registro(l, l.situacao() == Situacao.RETIRADA && !hoje.isBefore(l.fim()),
                l.situacao() == Situacao.RESERVADA && !hoje.isBefore(l.fim()))).toList();
        return new Painel(registros, new Resumo(
                lista.stream().filter(l -> l.situacao() == Situacao.RESERVADA).count(),
                lista.stream().filter(l -> l.situacao() == Situacao.RETIRADA).count(),
                registros.stream().filter(Registro::atrasada).count(), registros.stream().filter(Registro::reservaExpirada).count(),
                lista.stream().filter(l -> l.situacao() == Situacao.DEVOLVIDA).count(),
                lista.stream().filter(l -> l.situacao() == Situacao.CANCELADA).count(),
                registros.stream().filter(r -> r.locacao().situacao() == Situacao.RETIRADA ||
                        r.locacao().situacao() == Situacao.RESERVADA && !r.reservaExpirada())
                        .map(r -> r.locacao().valorPrevisto()).reduce(ZERO, BigDecimal::add)));
    }
    private static void exigir(boolean condicao, String mensagem) { if (!condicao) throw erro(mensagem); }
    private static IllegalArgumentException erro(String mensagem) { return new IllegalArgumentException(mensagem); }
}
