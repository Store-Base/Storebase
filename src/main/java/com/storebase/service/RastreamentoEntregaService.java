package com.storebase.service;

import com.storebase.model.EntregaFrota;
import com.storebase.model.RastreamentoEntrega.*;
import com.storebase.model.RegistroAuditoria.Acao;
import com.storebase.model.RegistroAuditoria.Alteracao;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.repository.EntregaFrotaRepository;
import com.storebase.repository.RastreamentoEntregaRepository;
import com.storebase.util.Contexto;
import com.storebase.util.UsuarioAtual;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class RastreamentoEntregaService {
    private static final Set<String> UFS = Set.of("AC","AL","AP","AM","BA","CE","DF","ES","GO","MA","MT","MS","MG",
            "PA","PB","PI","PR","RJ","RN","RS","RO","RR","SC","SP","SE","TO");
    private final RastreamentoEntregaRepository repository;
    private final EntregaFrotaRepository entregas;
    private final EmpresaService empresas;
    private final AuditoriaService auditoria;

    public RastreamentoEntregaService(RastreamentoEntregaRepository repository, EntregaFrotaRepository entregas,
                                       EmpresaService empresas, AuditoriaService auditoria) {
        this.repository = repository;
        this.entregas = entregas;
        this.empresas = empresas;
        this.auditoria = auditoria;
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Painel painel(LocalDate inicio, LocalDate fim) {
        empresas.conferirFrota();
        if (inicio == null || fim == null || inicio.isAfter(fim)) throw new IllegalArgumentException("Confira o período.");
        var posicoes = repository.ultimas(inicio, fim).stream().collect(Collectors.toMap(Posicao::entregaId, Function.identity()));
        var links = repository.links(Contexto.empresa(), inicio, fim).stream()
                .collect(Collectors.toMap(RastreamentoEntregaRepository.LinkDaEntrega::entregaId, Function.identity()));
        List<Item> itens = entregas.painel(inicio, fim).stream().map(e -> {
            var link = links.get(e.id());
            return new Item(e, posicoes.get(e.id()), link == null ? null : new LinkInfo(link.expiraEm(), link.ativo()));
        }).toList();
        var emRota = itens.stream().filter(i -> i.entrega().situacao() == EntregaFrota.Situacao.EM_ROTA).toList();
        return new Painel(itens, new Resumo(emRota.size(), emRota.stream().filter(i -> i.ultimaPosicao() == null).count(),
                emRota.stream().filter(i -> i.ultimaPosicao() != null && i.ultimaPosicao().etapa() == Etapa.OCORRENCIA).count(),
                itens.stream().filter(i -> i.link() != null && i.link().ativo()).count()));
    }

    @Transactional(readOnly = true)
    public List<Posicao> historico(int entrega) {
        empresas.conferirFrota();
        buscarEntrega(entrega, false);
        return repository.historico(entrega);
    }

    @Transactional
    public Posicao registrar(int entrega, Entrada entrada) {
        empresas.conferirFrota();
        Entrada e = validar(entrada);
        // Trava a mesma linha que o despacho, o recebimento, a falha ou o cancelamento da entrega.
        EntregaFrota atual = buscarEntrega(entrega, true);
        if (atual.situacao() != EntregaFrota.Situacao.EM_ROTA)
            throw new IllegalArgumentException("Registre posições somente durante o despacho da entrega.");
        if (!Objects.equals(atual.revisao(), e.revisaoEntrega()))
            throw new IllegalArgumentException("A entrega mudou. Atualize a tela antes de registrar a posição.");
        int despacho = repository.despacho(entrega).orElseThrow(() -> new IllegalArgumentException("Despacho não encontrado."));
        int id = repository.registrar(entrega, despacho, e, UsuarioAtual.id());
        auditoria.registrarCadastro(Entidade.POSICAO_ENTREGA, id);
        return repository.buscar(entrega, id, false).orElseThrow();
    }

    @Transactional
    public Posicao cancelar(int entrega, int id, Cancelamento c) {
        empresas.conferirFrota();
        String motivo = texto(c == null ? null : c.motivo(), 250, "Motivo", true);
        buscarEntrega(entrega, true);
        var p = repository.buscar(entrega, id, true).orElseThrow(() -> new IllegalArgumentException("Posição não encontrada."));
        if (p.canceladaEm() != null) throw new IllegalArgumentException("Posição já cancelada.");
        repository.cancelar(id, motivo, UsuarioAtual.id());
        auditoria.registrarAcontecimento(Entidade.POSICAO_ENTREGA, id, p.cidade(), Acao.CANCELADA,
                List.of(new Alteracao("motivo_cancelamento", null, motivo)));
        return repository.buscar(entrega, id, false).orElseThrow();
    }

    @Transactional
    public LinkCriado gerar(int entrega, GerarLink entrada) {
        empresas.conferirFrota();
        int dias = entrada == null || entrada.dias() == null ? 7 : entrada.dias();
        if (dias < 1 || dias > 30) throw new IllegalArgumentException("Escolha validade de 1 a 30 dias.");
        var e = buscarEntrega(entrega, true);
        String token = TokensRastreamento.novo();
        var expira = repository.gerarLink(Contexto.empresa(), entrega, TokensRastreamento.hash(token), dias, UsuarioAtual.id());
        auditoria.registrarAcontecimento(Entidade.ENTREGA_FROTA, entrega, e.destinatario(), Acao.ALTERACAO,
                List.of(new Alteracao("link_acompanhamento", null, "Gerado ou substituído; validade de " + dias + " dias")));
        return new LinkCriado(token, expira);
    }

    @Transactional
    public void revogar(int entrega) {
        empresas.conferirFrota();
        var e = buscarEntrega(entrega, true);
        if (!repository.revogarLink(Contexto.empresa(), entrega)) throw new IllegalArgumentException("Não há link ativo.");
        auditoria.registrarAcontecimento(Entidade.ENTREGA_FROTA, entrega, e.destinatario(), Acao.ALTERACAO,
                List.of(new Alteracao("link_acompanhamento", "Ativo", "Revogado")));
    }

    private EntregaFrota buscarEntrega(int id, boolean travar) {
        return entregas.buscar(id, travar).orElseThrow(() -> new IllegalArgumentException("Entrega não encontrada."));
    }

    static Entrada validar(Entrada e) {
        if (e == null || e.etapa() == null || e.uf() == null || e.fonte() == null || e.revisaoEntrega() == null)
            throw new IllegalArgumentException("Confira etapa, UF, origem e revisão da entrega.");
        String uf = e.uf().strip().toUpperCase(Locale.ROOT);
        if (!UFS.contains(uf)) throw new IllegalArgumentException("UF inválida.");
        if ((e.latitude() == null) != (e.longitude() == null) || e.fonte() == Fonte.DISPOSITIVO && e.latitude() == null)
            throw new IllegalArgumentException("Informe latitude e longitude juntas.");
        return new Entrada(e.etapa(), uf, texto(e.cidade(), 100, "Cidade", true), coordenada(e.latitude(), 90),
                coordenada(e.longitude(), 180), e.fonte(), texto(e.observacoes(), 500, "Observações", false), e.revisaoEntrega());
    }

    private static BigDecimal coordenada(BigDecimal n, int limite) {
        if (n == null) return null;
        if (n.abs().compareTo(BigDecimal.valueOf(limite)) > 0 || n.stripTrailingZeros().scale() > 6)
            throw new IllegalArgumentException("Confira as coordenadas. Use até seis casas decimais.");
        return n.setScale(6);
    }

    private static String texto(String v, int limite, String nome, boolean obrigatorio) {
        String s = v == null ? "" : v.strip();
        if (s.length() > limite || (obrigatorio && s.isEmpty())) throw new IllegalArgumentException("Confira o campo " + nome + ".");
        return s.isEmpty() ? null : s;
    }
}
