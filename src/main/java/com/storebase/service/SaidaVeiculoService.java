package com.storebase.service;

import com.storebase.model.RegistroAuditoria.Acao;
import com.storebase.model.RegistroAuditoria.Alteracao;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.model.SaidaVeiculo;
import com.storebase.model.SaidaVeiculo.*;
import com.storebase.model.Veiculo;
import com.storebase.model.ReservaVeiculo;
import com.storebase.repository.ReservaVeiculoRepository;
import com.storebase.repository.SaidaVeiculoRepository;
import com.storebase.repository.VeiculoRepository;
import com.storebase.util.UsuarioAtual;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

@Service
public class SaidaVeiculoService {
    private final SaidaVeiculoRepository repository;
    private final VeiculoRepository veiculos;
    private final ReservaVeiculoRepository reservas;
    private final EmpresaService empresas;
    private final AuditoriaService auditoria;

    public SaidaVeiculoService(SaidaVeiculoRepository repository, VeiculoRepository veiculos,
                               EmpresaService empresas, AuditoriaService auditoria, ReservaVeiculoRepository reservas) {
        this.repository = repository;
        this.veiculos = veiculos;
        this.empresas = empresas;
        this.auditoria = auditoria;
        this.reservas = reservas;
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Opcoes opcoes() {
        empresas.conferirFrota();
        return new Opcoes(repository.veiculos(), repository.motoristas(), reservas.elegiveis(LocalDateTime.now()));
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Painel painel(Integer veiculo, LocalDate inicio, LocalDate fim) {
        empresas.conferirFrota();
        if (inicio == null || fim == null || inicio.isAfter(fim))
            throw new IllegalArgumentException("Confira o período.");
        if (veiculo != null && repository.veiculos().stream().noneMatch(v -> v.id() == veiculo))
            throw new IllegalArgumentException("Veículo não encontrado.");
        return resumir(repository.painel(veiculo, inicio, fim), LocalDateTime.now());
    }

    @Transactional
    public SaidaVeiculo registrar(Entrada entrada) {
        empresas.conferirFrota();
        Entrada e = validar(entrada, LocalDateTime.now());
        Veiculo v = veiculos.travar(e.veiculoId()).orElseThrow(() -> new IllegalArgumentException("Veículo não encontrado."));
        var m = repository.travarMotorista(e.motoristaId()).orElseThrow(() -> new IllegalArgumentException("Motorista não encontrado."));
        if (v.situacao() != Veiculo.Situacao.DISPONIVEL)
            throw new IllegalArgumentException("O veículo precisa estar disponível para sair.");
        if (!m.ativo()) throw new IllegalArgumentException("Motorista inativo.");
        if (m.validade().isBefore(LocalDate.now())) throw new IllegalArgumentException("A CNH do motorista está vencida.");
        if (repository.veiculoEmViagem(v.id())) throw new IllegalArgumentException("O veículo já está em viagem.");
        if (repository.motoristaEmViagem(m.id())) throw new IllegalArgumentException("O motorista já está em viagem.");
        if (e.kmSaida() < v.km())
            throw new IllegalArgumentException("O km de saída não pode ser menor que o hodômetro atual (" + v.km() + ").");
        LocalDateTime agora = LocalDateTime.now();
        ReservaVeiculo reserva = e.reservaId() == null ? null : reservas.buscar(e.reservaId(), true)
                .orElseThrow(() -> new IllegalArgumentException("Reserva não encontrada."));
        LocalDateTime retorno = conferirReserva(reserva, e.veiculoId(), e.motoristaId(), agora, e.retornoPrevisto());
        if (retorno != null && !retorno.isAfter(agora))
            throw new IllegalArgumentException("O retorno previsto precisa ser posterior ao momento atual.");
        conferirReservasFuturas(e.veiculoId(), e.motoristaId(), agora, retorno, e.reservaId());
        Entrada validada = new Entrada(e.veiculoId(), e.motoristaId(), e.destino(), e.finalidade(),
                retorno, e.kmSaida(), e.combustivelSaida(), e.avariasSaida(), e.observacoes(), e.reservaId());
        int id = repository.inserir(validada, UsuarioAtual.id());
        auditoria.registrarCadastro(Entidade.SAIDA_VEICULO, id);
        if (reserva != null) {
            var antes = auditoria.fotografar(Entidade.RESERVA_VEICULO, reserva.id());
            reservas.utilizar(reserva.id(), id);
            reservas.evento(reserva.id(), ReservaVeiculo.Acao.UTILIZACAO, null, UsuarioAtual.id());
            auditoria.registrar(antes);
        }
        return buscar(id, false);
    }

    @Transactional
    public SaidaVeiculo atualizar(int id, Edicao entrada) {
        empresas.conferirFrota();
        SaidaVeiculo atual = buscar(id, true);
        conferirRevisao(atual, entrada == null ? null : entrada.revisao());
        exigirEmViagem(atual);
        Edicao e = validar(entrada, atual.saidaEm(), LocalDateTime.now(), atual.retornoPrevisto());
        // Alterar a previsão de retorno também altera a ocupação planejada. Use a mesma ordem de travas da reserva.
        if (!Objects.equals(e.retornoPrevisto(), atual.retornoPrevisto())) {
            veiculos.travar(atual.veiculoId()).orElseThrow(() -> new IllegalArgumentException("Veículo não encontrado."));
            repository.travarMotorista(atual.motoristaId()).orElseThrow(() -> new IllegalArgumentException("Motorista não encontrado."));
            conferirReservasFuturas(atual.veiculoId(), atual.motoristaId(), LocalDateTime.now(), e.retornoPrevisto(), null);
        }
        var antes = auditoria.fotografar(Entidade.SAIDA_VEICULO, id);
        repository.atualizar(id, e);
        auditoria.registrar(antes);
        return buscar(id, false);
    }

    @Transactional
    public SaidaVeiculo retornar(int id, Retorno entrada) {
        empresas.conferirFrota();
        SaidaVeiculo atual = buscar(id, true);
        conferirRevisao(atual, entrada == null ? null : entrada.revisao());
        exigirEmViagem(atual);
        conferirEntregas(id);
        Retorno r = validar(entrada, atual.kmSaida());
        Veiculo v = veiculos.travar(atual.veiculoId()).orElseThrow(() -> new IllegalArgumentException("Veículo não encontrado."));
        repository.retornar(id, r, UsuarioAtual.id());
        auditoria.registrarAcontecimento(Entidade.SAIDA_VEICULO, id, atual.destino(), Acao.FINALIZADA,
                List.of(new Alteracao("situacao", atual.situacao().name(), Situacao.RETORNADA.name()),
                        new Alteracao("km_retorno", null, String.valueOf(r.kmRetorno())),
                        new Alteracao("combustivel_retorno", null, r.combustivelRetorno().name())));
        if (r.kmRetorno() > v.km()) {
            var antes = auditoria.fotografar(Entidade.VEICULO, v.id());
            veiculos.atualizarKm(v.id(), r.kmRetorno());
            auditoria.registrar(antes);
        }
        return buscar(id, false);
    }

    @Transactional
    public SaidaVeiculo cancelar(int id, Cancelamento c) {
        empresas.conferirFrota();
        SaidaVeiculo atual = buscar(id, true);
        conferirRevisao(atual, c == null ? null : c.revisao());
        exigirEmViagem(atual);
        conferirEntregas(id);
        String motivo = texto(c.motivo(), 250, "Motivo", true);
        repository.cancelar(id, motivo, UsuarioAtual.id());
        auditoria.registrarAcontecimento(Entidade.SAIDA_VEICULO, id, atual.destino(), Acao.CANCELADA,
                List.of(new Alteracao("situacao", atual.situacao().name(), Situacao.CANCELADA.name()),
                        new Alteracao("motivo_cancelamento", null, motivo)));
        return buscar(id, false);
    }

    static LocalDateTime conferirReserva(ReservaVeiculo reserva, int veiculo, int motorista, LocalDateTime agora,
                                         LocalDateTime retorno) {
        if (reserva == null) return retorno;
        if (reserva.situacao() != ReservaVeiculo.Situacao.AGENDADA || reserva.veiculoId() != veiculo
                || reserva.motoristaId() != motorista || agora.isBefore(reserva.inicio()) || !agora.isBefore(reserva.fim()))
            throw new IllegalArgumentException("A reserva precisa estar agendada para esse veículo e motorista no horário atual.");
        if (retorno != null && retorno.isAfter(reserva.fim()))
            throw new IllegalArgumentException("O retorno não pode ultrapassar o término da reserva escolhida.");
        return retorno == null ? reserva.fim() : retorno;
    }

    private void conferirReservasFuturas(int veiculo, int motorista, LocalDateTime agora, LocalDateTime retorno, Integer ignorar) {
        if (reservas.conflitoReserva(veiculo, motorista, agora, retorno, ignorar))
            throw new IllegalArgumentException("O veículo ou motorista está reservado no intervalo da viagem. Escolha a reserva vigente ou ajuste o retorno.");
    }

    private void conferirEntregas(int id) {
        if (repository.temEntregaEmRota(id))
            throw new IllegalArgumentException("Há entregas em rota. Registre o recebimento, a tentativa ou o cancelamento antes de encerrar a saída.");
    }

    private static void exigirEmViagem(SaidaVeiculo s) {
        if (s.situacao() != Situacao.EM_VIAGEM)
            throw new IllegalArgumentException("Só é possível alterar saídas que ainda estão em viagem.");
    }

    private static void conferirRevisao(SaidaVeiculo atual, Integer revisao) {
        if (!Objects.equals(atual.revisao(), revisao))
            throw new IllegalArgumentException("A saída mudou. Atualize a lista antes de alterar novamente.");
    }

    private SaidaVeiculo buscar(int id, boolean travar) {
        return repository.buscar(id, travar).orElseThrow(() -> new IllegalArgumentException("Saída não encontrada."));
    }

    static Entrada validar(Entrada e, LocalDateTime agora) {
        if (e == null || e.veiculoId() == null || e.veiculoId() <= 0 || e.motoristaId() == null || e.motoristaId() <= 0
                || e.kmSaida() == null || e.kmSaida() < 0 || e.combustivelSaida() == null
                || (e.reservaId() != null && e.reservaId() <= 0))
            throw new IllegalArgumentException("Confira veículo, motorista, quilometragem e combustível.");
        return new Entrada(e.veiculoId(), e.motoristaId(), texto(e.destino(), 120, "Destino", true),
                texto(e.finalidade(), 120, "Finalidade", false), previsto(e.retornoPrevisto(), agora, null),
                e.kmSaida(), e.combustivelSaida(), texto(e.avariasSaida(), 500, "Avarias na saída", false),
                texto(e.observacoes(), 500, "Observações", false), e.reservaId());
    }

    static Edicao validar(Edicao e, LocalDateTime saida, LocalDateTime agora, LocalDateTime previstoAtual) {
        if (e == null) throw new IllegalArgumentException("Confira os dados da saída.");
        return new Edicao(texto(e.destino(), 120, "Destino", true), texto(e.finalidade(), 120, "Finalidade", false),
                previsto(e.retornoPrevisto(), agora, previstoAtual), texto(e.avariasSaida(), 500, "Avarias na saída", false),
                texto(e.observacoes(), 500, "Observações", false), e.revisao());
    }

    static Retorno validar(Retorno r, int kmSaida) {
        if (r == null || r.kmRetorno() == null || r.combustivelRetorno() == null)
            throw new IllegalArgumentException("Informe o km e o combustível do retorno.");
        if (r.kmRetorno() < kmSaida)
            throw new IllegalArgumentException("O km de retorno não pode ser menor que o km de saída (" + kmSaida + ").");
        return new Retorno(r.kmRetorno(), r.combustivelRetorno(), texto(r.avariasRetorno(), 500, "Avarias no retorno", false),
                texto(r.observacoes(), 500, "Observações", false), r.revisao());
    }

    /** O retorno previsto precisa ser futuro, exceto quando a edição mantém um valor que já passou. */
    private static LocalDateTime previsto(LocalDateTime v, LocalDateTime agora, LocalDateTime mantido) {
        if (v == null) return null;
        if (v.equals(mantido)) return v;
        if (!v.isAfter(agora)) throw new IllegalArgumentException("O retorno previsto precisa ser posterior ao momento atual.");
        return v;
    }

    private static String texto(String v, int limite, String nome, boolean obrigatorio) {
        String s = v == null ? "" : v.strip();
        if (s.length() > limite || (obrigatorio && s.isEmpty())) throw new IllegalArgumentException("Confira o campo " + nome + ".");
        return s.isEmpty() ? null : s;
    }

    static Prazo prazo(SaidaVeiculo s, LocalDateTime agora) {
        if (s.situacao() != Situacao.EM_VIAGEM) return Prazo.ENCERRADA;
        if (s.retornoPrevisto() == null) return Prazo.SEM_PREVISAO;
        return s.retornoPrevisto().isBefore(agora) ? Prazo.ATRASADA : Prazo.NO_PRAZO;
    }

    static Painel resumir(List<SaidaVeiculo> registros, LocalDateTime agora) {
        List<Item> itens = registros.stream().map(s -> new Item(s, prazo(s, agora), minutos(s, agora))).toList();
        List<SaidaVeiculo> retornadas = registros.stream().filter(s -> s.situacao() == Situacao.RETORNADA).toList();
        return new Painel(itens, new Resumo(
                registros.stream().filter(s -> s.situacao() == Situacao.EM_VIAGEM).count(),
                itens.stream().filter(i -> i.prazo() == Prazo.ATRASADA).count(), retornadas.size(),
                retornadas.stream().mapToLong(SaidaVeiculo::kmRodados).sum(),
                retornadas.stream().filter(s -> s.avariasRetorno() != null).count()));
    }

    private static long minutos(SaidaVeiculo s, LocalDateTime agora) {
        LocalDateTime fim = s.situacao() == Situacao.RETORNADA ? s.retornoEm()
                : s.situacao() == Situacao.CANCELADA ? s.canceladoEm() : agora;
        return Math.max(0, Duration.between(s.saidaEm(), fim).toMinutes());
    }
}
