package com.storebase.service;

import com.storebase.model.ReservaVeiculo;
import com.storebase.model.ReservaVeiculo.*;
import com.storebase.model.RegistroAuditoria;
import com.storebase.model.Veiculo;
import com.storebase.repository.FuncionarioRepository;
import com.storebase.repository.ReservaVeiculoRepository;
import com.storebase.repository.SaidaVeiculoRepository;
import com.storebase.repository.VeiculoRepository;
import com.storebase.util.Contexto;
import com.storebase.util.UsuarioAtual;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

@Service
public class ReservaVeiculoService {
    private static final RegistroAuditoria.Entidade ENTIDADE = RegistroAuditoria.Entidade.RESERVA_VEICULO;
    private final ReservaVeiculoRepository repository;
    private final VeiculoRepository veiculos;
    private final SaidaVeiculoRepository saidas;
    private final FuncionarioRepository funcionarios;
    private final EmpresaService empresas;
    private final AuditoriaService auditoria;

    public ReservaVeiculoService(ReservaVeiculoRepository repository, VeiculoRepository veiculos,
            SaidaVeiculoRepository saidas, FuncionarioRepository funcionarios, EmpresaService empresas, AuditoriaService auditoria) {
        this.repository = repository;
        this.veiculos = veiculos;
        this.saidas = saidas;
        this.funcionarios = funcionarios;
        this.empresas = empresas;
        this.auditoria = auditoria;
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Opcoes opcoes() {
        empresas.conferirFrota();
        return new Opcoes(saidas.veiculos(), saidas.motoristas(),
                funcionarios.listarTodos().stream().filter(f -> f.entraNa(Contexto.empresa()))
                        .map(f -> new FuncionarioOpcao(f.getId(), f.getNome())).toList(), UsuarioAtual.id());
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Painel painel(LocalDate inicio, LocalDate fim) {
        empresas.conferirFrota();
        if (inicio == null || fim == null || inicio.isAfter(fim) || fim.isAfter(inicio.plusYears(1)))
            throw new IllegalArgumentException("Informe um período de até um ano.");
        return resumir(repository.painel(inicio.atStartOfDay(), fim.plusDays(1).atStartOfDay()), LocalDateTime.now());
    }

    @Transactional(readOnly = true)
    public List<Evento> historico(int id) {
        empresas.conferirFrota();
        buscar(id, false);
        return repository.historico(id);
    }

    @Transactional
    public ReservaVeiculo registrar(Entrada entrada) {
        empresas.conferirFrota();
        Entrada e = validar(entrada, LocalDateTime.now(), null);
        travarRecursos(e);
        conferirConflitos(e, null, LocalDateTime.now());
        int id = repository.inserir(e, UsuarioAtual.id());
        repository.evento(id, Acao.CADASTRO, null, UsuarioAtual.id());
        auditoria.registrarCadastro(ENTIDADE, id);
        return buscar(id, false);
    }

    @Transactional
    public ReservaVeiculo atualizar(int id, Edicao edicao) {
        empresas.conferirFrota();
        if (edicao == null) throw new IllegalArgumentException("Confira os dados da reserva.");
        // O veículo e motorista não mudam na edição. Trave os recursos antes da reserva, na mesma ordem da saída.
        ReservaVeiculo inicial = buscar(id, false);
        Entrada e = validar(new Entrada(inicial.veiculoId(), inicial.motoristaId(), edicao.solicitanteId(),
                edicao.inicio(), edicao.fim(), edicao.destino(), edicao.finalidade(), edicao.observacoes()),
                LocalDateTime.now(), inicial.inicio());
        travarRecursos(e);
        ReservaVeiculo atual = buscar(id, true);
        exigirAgendada(atual, edicao.revisao());
        conferirConflitos(e, id, LocalDateTime.now());
        var antes = auditoria.fotografar(ENTIDADE, id);
        repository.atualizar(id, e);
        repository.evento(id, Acao.EDICAO, null, UsuarioAtual.id());
        auditoria.registrar(antes);
        return buscar(id, false);
    }

    @Transactional
    public ReservaVeiculo cancelar(int id, Cancelamento c) {
        empresas.conferirFrota();
        ReservaVeiculo atual = buscar(id, true);
        exigirAgendada(atual, c == null ? null : c.revisao());
        String motivo = texto(c.motivo(), 250, "Motivo", true);
        repository.cancelar(id, motivo, UsuarioAtual.id());
        repository.evento(id, Acao.CANCELAMENTO, motivo, UsuarioAtual.id());
        auditoria.registrarAcontecimento(ENTIDADE, id, atual.destino(), RegistroAuditoria.Acao.CANCELADA,
                List.of(new RegistroAuditoria.Alteracao("motivo_cancelamento", null, motivo)));
        return buscar(id, false);
    }

    private ReservaVeiculo buscar(int id, boolean travar) {
        return repository.buscar(id, travar).orElseThrow(() -> new IllegalArgumentException("Reserva não encontrada."));
    }

    private static void exigirAgendada(ReservaVeiculo atual, Integer revisao) {
        if (!Objects.equals(atual.revisao(), revisao))
            throw new IllegalArgumentException("A reserva mudou. Atualize a tela.");
        if (atual.situacao() != Situacao.AGENDADA)
            throw new IllegalArgumentException("Somente reservas agendadas podem ser alteradas.");
    }

    private void travarRecursos(Entrada e) {
        var v = veiculos.travar(e.veiculoId()).orElseThrow(() -> new IllegalArgumentException("Veículo não encontrado."));
        var m = saidas.travarMotorista(e.motoristaId()).orElseThrow(() -> new IllegalArgumentException("Motorista não encontrado."));
        if (v.situacao() != Veiculo.Situacao.DISPONIVEL)
            throw new IllegalArgumentException("O veículo precisa estar disponível no cadastro da frota.");
        if (!m.ativo() || m.validade().isBefore(e.fim().toLocalDate()))
            throw new IllegalArgumentException("Informe motorista ativo com CNH válida até o fim da reserva.");
        if (funcionarios.buscarPorId(e.solicitanteId()).filter(f -> f.entraNa(Contexto.empresa())).isEmpty())
            throw new IllegalArgumentException("Solicitante ativo da empresa não encontrado.");
    }

    private void conferirConflitos(Entrada e, Integer id, LocalDateTime agora) {
        if (!e.fim().isAfter(agora)) throw new IllegalArgumentException("O término da reserva precisa estar no futuro.");
        if (repository.conflitoReserva(e.veiculoId(), e.motoristaId(), e.inicio(), e.fim(), id))
            throw new IllegalArgumentException("O veículo ou motorista já está reservado nesse período.");
        if (repository.conflitoSaida(e.veiculoId(), e.motoristaId(), e.inicio(), e.fim(), agora))
            throw new IllegalArgumentException("O veículo ou motorista está em viagem no período ou sem horário de retorno confiável.");
    }

    static Entrada validar(Entrada e, LocalDateTime agora, LocalDateTime inicioMantido) {
        if (e == null || e.veiculoId() == null || e.veiculoId()<=0 || e.motoristaId() == null || e.motoristaId()<=0
                || e.solicitanteId() == null || e.solicitanteId()<=0 || e.inicio() == null || e.fim() == null)
            throw new IllegalArgumentException("Informe veículo, motorista, solicitante e intervalo.");
        if ((!Objects.equals(inicioMantido, e.inicio()) && e.inicio().isBefore(agora)) || !e.fim().isAfter(e.inicio())
                || !e.fim().isAfter(agora) || e.fim().isAfter(e.inicio().plusYears(1)))
            throw new IllegalArgumentException("Informe início futuro e término posterior, com duração de até um ano.");
        return new Entrada(e.veiculoId(),e.motoristaId(),e.solicitanteId(),e.inicio(),e.fim(),
                texto(e.destino(),120,"Destino",true), texto(e.finalidade(),120,"Finalidade",false),
                texto(e.observacoes(),500,"Observações",false));
    }

    static Painel resumir(List<ReservaVeiculo> registros, LocalDateTime agora) {
        var itens = registros.stream().map(r -> new Item(r, prazo(r, agora))).toList();
        return new Painel(itens, new Resumo(itens.stream().filter(i -> i.prazo() == Prazo.FUTURA).count(),
                itens.stream().filter(i -> i.prazo() == Prazo.EM_HORARIO).count(),
                itens.stream().filter(i -> i.prazo() == Prazo.VENCIDA).count(),
                registros.stream().filter(r -> r.situacao() == Situacao.UTILIZADA).count(),
                registros.stream().filter(r -> r.situacao() == Situacao.CANCELADA).count()));
    }

    static Prazo prazo(ReservaVeiculo r, LocalDateTime agora) {
        if (r.situacao() != Situacao.AGENDADA) return Prazo.ENCERRADA;
        if (!agora.isBefore(r.fim())) return Prazo.VENCIDA;
        return agora.isBefore(r.inicio()) ? Prazo.FUTURA : Prazo.EM_HORARIO;
    }

    private static String texto(String v, int limite, String nome, boolean obrigatorio) {
        String s = v == null ? "" : v.strip();
        if (s.length() > limite || (obrigatorio && s.isEmpty())) throw new IllegalArgumentException("Confira o campo " + nome + ".");
        return s.isEmpty() ? null : s;
    }
}
