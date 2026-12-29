package com.storebase.service;

import com.storebase.model.ManutencaoFrota;
import com.storebase.model.ManutencaoFrota.*;
import com.storebase.model.RegistroAuditoria.Acao;
import com.storebase.model.RegistroAuditoria.Alteracao;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.model.Veiculo;
import com.storebase.repository.ManutencaoFrotaRepository;
import com.storebase.repository.VeiculoRepository;
import com.storebase.util.Dinheiro;
import com.storebase.util.UsuarioAtual;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

@Service
public class ManutencaoFrotaService {
    private final ManutencaoFrotaRepository repository;
    private final VeiculoRepository veiculos;
    private final EmpresaService empresas;
    private final AuditoriaService auditoria;

    public ManutencaoFrotaService(ManutencaoFrotaRepository repository, VeiculoRepository veiculos,
                                  EmpresaService empresas, AuditoriaService auditoria) {
        this.repository = repository;
        this.veiculos = veiculos;
        this.empresas = empresas;
        this.auditoria = auditoria;
    }

    public List<VeiculoOpcao> opcoes() {
        empresas.conferirFrota();
        return repository.veiculos();
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Painel painel(Integer veiculo, LocalDate inicio, LocalDate fim) {
        empresas.conferirFrota();
        if (inicio == null || fim == null || inicio.isAfter(fim))
            throw new IllegalArgumentException("Confira o período.");
        if (veiculo != null && repository.veiculos().stream().noneMatch(v -> v.id() == veiculo))
            throw new IllegalArgumentException("Veículo não encontrado.");
        return resumir(repository.painel(veiculo, inicio, fim), LocalDate.now());
    }

    @Transactional
    public ManutencaoFrota cadastrar(Entrada entrada) {
        empresas.conferirFrota();
        Entrada e = validar(entrada, LocalDate.now());
        Veiculo v = travarVeiculo(e.veiculoId());
        if (v.situacao() == Veiculo.Situacao.INATIVO) throw new IllegalArgumentException("Veículo inativo.");
        int id = repository.inserir(e, UsuarioAtual.id());
        auditoria.registrarCadastro(Entidade.MANUTENCAO_FROTA, id);
        atualizarKm(v, e);
        return buscar(id, false);
    }

    @Transactional
    public ManutencaoFrota atualizar(int id, Entrada entrada) {
        empresas.conferirFrota();
        Entrada e = validar(entrada, LocalDate.now());
        ManutencaoFrota atual = buscar(id, true);
        conferirRevisao(atual, e.revisao());
        if (atual.veiculoId() != e.veiculoId() || atual.situacao() == Situacao.CANCELADA
                || atual.situacao() == Situacao.CONCLUIDA
                || (atual.situacao() == Situacao.EM_ANDAMENTO && e.situacao() == Situacao.PROGRAMADA))
            throw new IllegalArgumentException("Não é possível alterar o veículo ou retornar a uma etapa anterior.");
        Veiculo v = travarVeiculo(e.veiculoId());
        if (v.situacao() == Veiculo.Situacao.INATIVO && atual.situacao() == Situacao.PROGRAMADA
                && e.situacao() != Situacao.PROGRAMADA)
            throw new IllegalArgumentException("Veículo inativo.");
        var antes = auditoria.fotografar(Entidade.MANUTENCAO_FROTA, id);
        repository.atualizar(id, e);
        auditoria.registrar(antes);
        atualizarKm(v, e);
        return buscar(id, false);
    }

    @Transactional
    public ManutencaoFrota cancelar(int id, Cancelamento c) {
        empresas.conferirFrota();
        ManutencaoFrota atual = buscar(id, true);
        conferirRevisao(atual, c == null ? null : c.revisao());
        if (atual.situacao() == Situacao.CANCELADA) throw new IllegalArgumentException("Manutenção já cancelada.");
        String motivo = texto(c.motivo(), 250, "Motivo", true);
        repository.cancelar(id, motivo, UsuarioAtual.id());
        auditoria.registrarAcontecimento(Entidade.MANUTENCAO_FROTA, id, atual.servico(), Acao.CANCELADA,
                List.of(new Alteracao("situacao", atual.situacao().name(), Situacao.CANCELADA.name()),
                        new Alteracao("motivo_cancelamento", null, motivo)));
        return buscar(id, false);
    }

    private static void conferirRevisao(ManutencaoFrota atual, Integer revisao) {
        if (!Objects.equals(atual.revisao(), revisao))
            throw new IllegalArgumentException("A manutenção mudou. Atualize a lista antes de editar novamente.");
    }

    private ManutencaoFrota buscar(int id, boolean travar) {
        return repository.buscar(id, travar).orElseThrow(() -> new IllegalArgumentException("Manutenção não encontrada."));
    }

    private Veiculo travarVeiculo(int id) {
        return veiculos.travar(id).orElseThrow(() -> new IllegalArgumentException("Veículo não encontrado."));
    }

    private void atualizarKm(Veiculo v, Entrada e) {
        if (e.situacao() == Situacao.CONCLUIDA && e.kmRealizado() > v.km()) {
            var antes = auditoria.fotografar(Entidade.VEICULO, v.id());
            veiculos.atualizarKm(v.id(), e.kmRealizado());
            auditoria.registrar(antes);
        }
    }

    static Entrada validar(Entrada e, LocalDate hoje) {
        if (e == null || e.veiculoId() == null || e.veiculoId() <= 0 || e.tipo() == null || e.situacao() == null
                || e.situacao() == Situacao.CANCELADA || (e.kmPrevisto() != null && e.kmPrevisto() < 0)
                || (e.kmRealizado() != null && e.kmRealizado() < 0))
            throw new IllegalArgumentException("Confira veículo, tipo, situação e quilometragem.");
        if (e.situacao() == Situacao.PROGRAMADA && e.dataPrevista() == null && e.kmPrevisto() == null)
            throw new IllegalArgumentException("Informe a data ou quilometragem prevista.");
        if (e.situacao() == Situacao.PROGRAMADA && e.dataInicio() != null
                || e.situacao() != Situacao.PROGRAMADA && (e.dataInicio() == null || e.dataInicio().isAfter(hoje)))
            throw new IllegalArgumentException("Confira a data de início.");
        boolean concluida = e.situacao() == Situacao.CONCLUIDA;
        if (concluida && (e.dataConclusao() == null || e.dataConclusao().isBefore(e.dataInicio())
                || e.dataConclusao().isAfter(hoje) || e.kmRealizado() == null)
                || !concluida && (e.dataConclusao() != null || e.kmRealizado() != null))
            throw new IllegalArgumentException("Confira a conclusão e a quilometragem realizada.");
        BigDecimal pecas = valor(e.pecas(), false), maoObra = valor(e.maoObra(), false), outros = valor(e.outros(), false);
        if (!concluida && (pecas.signum() > 0 || maoObra.signum() > 0 || outros.signum() > 0))
            throw new IllegalArgumentException("Informe os custos realizados apenas na conclusão.");
        return new Entrada(e.veiculoId(), e.tipo(), e.situacao(), texto(e.servico(), 120, "Serviço", true),
                texto(e.oficina(), 120, "Oficina", false), e.dataPrevista(), e.kmPrevisto(), e.dataInicio(),
                e.dataConclusao(), e.kmRealizado(), valor(e.valorPrevisto(), true), pecas, maoObra, outros,
                texto(e.comprovante(), 80, "Comprovante", false), texto(e.observacoes(), 500, "Observações", false), e.revisao());
    }

    private static BigDecimal valor(BigDecimal v, boolean opcional) {
        if (v == null) return opcional ? null : Dinheiro.ZERO;
        if (v.signum() < 0 || v.compareTo(new BigDecimal("999999999999.99")) > 0 || v.stripTrailingZeros().scale() > 2)
            throw new IllegalArgumentException("Informe valores não negativos com até duas casas decimais.");
        return v.setScale(2);
    }

    private static String texto(String v, int limite, String nome, boolean obrigatorio) {
        String s = v == null ? "" : v.strip();
        if (s.length() > limite || (obrigatorio && s.isEmpty())) throw new IllegalArgumentException("Confira o campo " + nome + ".");
        return s.isEmpty() ? null : s;
    }

    static Prazo prazo(ManutencaoFrota m, LocalDate hoje) {
        if (m.situacao() == Situacao.CONCLUIDA || m.situacao() == Situacao.CANCELADA) return Prazo.ENCERRADA;
        if (m.dataPrevista() == null && m.kmPrevisto() == null) return Prazo.SEM_PRAZO;
        if (m.dataPrevista() != null && !m.dataPrevista().isAfter(hoje)
                || m.kmPrevisto() != null && m.kmAtual() >= m.kmPrevisto()) return Prazo.VENCIDA;
        if (m.dataPrevista() != null && !m.dataPrevista().isAfter(hoje.plusDays(30))
                || m.kmPrevisto() != null && (long) m.kmPrevisto() - m.kmAtual() <= 500) return Prazo.PROXIMA;
        return Prazo.NO_PRAZO;
    }

    static Painel resumir(List<ManutencaoFrota> registros, LocalDate hoje) {
        List<Item> itens = registros.stream().map(m -> new Item(m, prazo(m, hoje))).toList();
        // Pendências independem do período. A consulta já recorta as conclusões e os cancelamentos pelas datas respectivas.
        List<ManutencaoFrota> concluidas = registros.stream().filter(m -> m.situacao() == Situacao.CONCLUIDA).toList();
        return new Painel(itens, new Resumo(registros.stream().filter(m -> m.situacao() == Situacao.PROGRAMADA).count(),
                registros.stream().filter(m -> m.situacao() == Situacao.EM_ANDAMENTO).count(),
                itens.stream().filter(i -> i.prazo() == Prazo.VENCIDA).count(),
                itens.stream().filter(i -> i.prazo() == Prazo.PROXIMA).count(), concluidas.size(),
                Dinheiro.somar(concluidas, ManutencaoFrota::total), Dinheiro.somar(concluidas, ManutencaoFrota::pecas),
                Dinheiro.somar(concluidas, ManutencaoFrota::maoObra), Dinheiro.somar(concluidas, ManutencaoFrota::outros)));
    }
}
