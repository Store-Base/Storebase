package com.storebase.service;

import com.storebase.model.AgendaTecnico.Agendamento;
import com.storebase.model.AgendaTecnico.Configuracao;
import com.storebase.model.AgendaTecnico.Entrada;
import com.storebase.model.AgendaTecnico.Periodo;
import com.storebase.model.AgendaTecnico.Pessoa;
import com.storebase.model.AgendaTecnico.Salvo;
import com.storebase.model.AgendaTecnico.Situacao;
import com.storebase.model.Servico;
import com.storebase.model.OrdemServico;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.repository.AgendaTecnicoRepository;
import com.storebase.repository.OrdemServicoRepository;
import com.storebase.util.Dinheiro;
import com.storebase.util.TextoUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

/** A agenda dos tecnicos: a sobrecarga e o choque de horario avisam, mas nao impedem. */
@Service
public class AgendaTecnicoService {

    private static final DateTimeFormatter DIA = DateTimeFormatter.ofPattern("dd/MM");
    private static final BigDecimal MAIOR_VALOR = new BigDecimal("99999999.99");
    private static final BigDecimal MAIOR_KM = new BigDecimal("999999.9");

    @Autowired
    private AgendaTecnicoRepository repository;

    @Autowired
    private com.storebase.repository.SalaoRepository salaoRepository;

    @Autowired
    private OrdemServicoRepository ordemRepository;

    @Autowired
    private OrdemServicoService ordemService;

    @Autowired
    private AuditoriaService auditoria;

    @Autowired
    private ServicoService servicoService;

    @Autowired
    private ClienteService clienteService;

    public Periodo periodo(LocalDate data, int dias) {
        if (dias < 1 || dias > 31) {
            throw new IllegalArgumentException("Escolha de 1 a 31 dias.");
        }
        return new Periodo(pessoas(), repository.entre(data, data.plusDays(dias - 1L)));
    }

    public List<Pessoa> pessoas() {
        int padrao = repository.configuracao().minutosDia();
        Map<Integer, Integer> limites = repository.limites();
        return ordemService.listarTecnicos().stream()
                .map(t -> new Pessoa(t.id(), t.nome(), limites.getOrDefault(t.id(), padrao))).toList();
    }

    public List<Agendamento> daOrdem(int ordemId) {
        ordemService.buscar(ordemId);
        return repository.daOrdem(ordemId);
    }

    public String enderecoDaOrdem(int ordemId) {
        return repository.enderecoDaOrdem(ordemId).orElse("");
    }

    @Transactional
    public Salvo agendar(Entrada entrada, int funcionarioId) {
        salaoRepository.travarAgenda();
        if (entrada.ordemId() != null) {
            travarAberta(entrada.ordemId());
        }
        Agendamento novo = preparar(entrada, entrada.ordemId(), null);
        conferirSalao(novo);
        int id = repository.inserir(novo, funcionarioId);
        anotar(novo, funcionarioId, "marcado");
        return new Salvo(id, aviso(novo, id));
    }

    @Transactional
    public Salvo atualizar(int id, Entrada entrada, int funcionarioId) {
        salaoRepository.travarAgenda();
        Agendamento atual = buscar(id);
        if (atual.ordemId() != null) {
            travarAberta(atual.ordemId());
        }
        Agendamento novo = preparar(entrada, atual.ordemId(), atual);
        conferirSalao(novo);
        repository.atualizar(id, novo);
        anotar(novo, funcionarioId, "alterado");
        return new Salvo(id, aviso(novo, id));
    }

    @Transactional
    public void excluir(int id, int funcionarioId) {
        salaoRepository.travarAgenda();
        Agendamento atual = buscar(id);
        if (atual.ordemId() != null) {
            travarAberta(atual.ordemId());
        }
        repository.excluir(id);
        anotar(atual, funcionarioId, "desmarcado");
    }

    @Transactional
    public void marcarSituacao(int id, Situacao situacao) {
        salaoRepository.travarAgenda();
        Agendamento atual=buscar(id);
        if (situacao == null) {
            throw new IllegalArgumentException("Escolha a situação do horário.");
        }
        if (situacao==Situacao.MARCADA || situacao==Situacao.CONFIRMADA) conferirSalao(atual);
        repository.marcarSituacao(id, situacao);
    }

    /** A reserva vira ordem de serviço, com o serviço da tabela e o mesmo profissional. */
    @Transactional
    public int abrirOrdem(int id, int funcionarioId) {
        repository.travar(id);
        Agendamento reserva = buscar(id);
        if (reserva.ordemId() != null) {
            throw new IllegalArgumentException("Este horário já está ligado a uma ordem de serviço.");
        }
        Servico servico = servico(reserva.servicoId());
        List<OrdemServico.ItemServico> servicos = List.of(new OrdemServico.ItemServico(servico.id(), servico.nome(), 1,
                servico.preco(), servico.codigo(), servico.aliquotaIss()));
        int ordemId = ordemService.abrir(new OrdemServico.Entrada(reserva.clienteId(), servico.nome(),
                reserva.observacao() == null ? servico.nome() : reserva.observacao(), null, null, reserva.tecnicoId(),
                reserva.data(), null, List.of(), null, null, null, null, null, null, servicos, null, null),
                funcionarioId);
        repository.ligarOrdem(id, ordemId);
        return ordemId;
    }

    /** O deslocamento da visita vira uma linha da mao de obra, uma vez so. */
    @Transactional
    public void cobrar(int id, int funcionarioId) {
        Integer ordemId = buscar(id).ordemId();
        if (ordemId == null) {
            throw new IllegalArgumentException("Abra a ordem de serviço antes de lançar o deslocamento.");
        }
        ordemRepository.travar(ordemId);
        Agendamento visita = buscar(id);
        if (visita.cobrado()) {
            throw new IllegalArgumentException("Este deslocamento já foi lançado na ordem.");
        }
        if (!visita.visita() || visita.valorDeslocamento().signum() == 0) {
            throw new IllegalArgumentException("Informe o valor do deslocamento antes de lançar.");
        }
        ordemService.lancarServico(ordemId, "Deslocamento, visita de " + DIA.format(visita.data()),
                visita.valorDeslocamento(), funcionarioId);
        repository.marcarCobrado(id);
    }

    private void conferirSalao(Agendamento a) {
        if (a.inicio()!=null && salaoRepository.conflitoSalao(a.tecnicoId(),a.data().atTime(a.inicio()),
                a.data().atTime(a.inicio()).plusMinutes(a.minutos()),0))
            throw new IllegalArgumentException("Este horário está reservado ou bloqueado na agenda do salão.");
    }

    private void travarAberta(int ordemId) {
        ordemRepository.travar(ordemId);
        ordemService.buscarAberta(ordemId);
    }

    private Servico servico(Integer id) {
        return servicoService.listar().stream().filter(s -> id != null && s.id() == id).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Escolha um serviço da tabela."));
    }

    public void definirLimite(int tecnicoId, Integer minutos) {
        if (ordemService.listarTecnicos().stream().noneMatch(t -> t.id() == tecnicoId)) {
            throw new IllegalArgumentException("Técnico não encontrado.");
        }
        if (minutos != null) {
            conferirMinutosDia(minutos);
        }
        repository.gravarLimite(tecnicoId, minutos);
    }

    public Configuracao configuracao() {
        return repository.configuracao();
    }

    @Transactional
    public void salvarConfiguracao(Configuracao c) {
        if (c.minutosDia() == null) {
            throw new IllegalArgumentException("Informe as horas de trabalho por dia.");
        }
        conferirMinutosDia(c.minutosDia());
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.CONFIGURACAO_ORDEM, 1);
        repository.salvarConfiguracao(new Configuracao(c.minutosDia(), valor(c.valorHora()), valor(c.valorKm()),
                valor(c.taxaVisita())));
        auditoria.registrar(antes);
    }

    private static void conferirMinutosDia(int minutos) {
        if (minutos < 30 || minutos > 1440) {
            throw new IllegalArgumentException("As horas por dia vão de 30 minutos a 24 horas.");
        }
    }

    private static BigDecimal valor(BigDecimal valor) {
        if (valor == null) {
            return null;
        }
        if (valor.signum() < 0 || valor.compareTo(MAIOR_VALOR) > 0) {
            throw new IllegalArgumentException("Valor inválido.");
        }
        return Dinheiro.arredondar(valor);
    }

    private Agendamento buscar(int id) {
        return repository.buscar(id)
                .orElseThrow(() -> new IllegalArgumentException("Compromisso não encontrado."));
    }

    /** @param atual nulo no compromisso novo */
    private Agendamento preparar(Entrada e, Integer ordemId, Agendamento atual) {
        Integer clienteId = null;
        Integer servicoId = null;
        if (ordemId == null) {
            clienteId = e.clienteId() != null ? e.clienteId() : atual == null ? null : atual.clienteId();
            servicoId = e.servicoId() != null ? e.servicoId() : atual == null ? null : atual.servicoId();
            if (clienteId == null) {
                throw new IllegalArgumentException("Escolha a ordem de serviço ou o cliente da reserva.");
            }
            clienteService.buscarPorId(clienteId);
            // O serviço que já estava marcado continua valendo, mesmo que tenha saído da tabela.
            if (atual == null || !java.util.Objects.equals(servicoId, atual.servicoId())) {
                servico(servicoId);
            }
        } else if (atual != null) {
            clienteId = atual.clienteId();
            servicoId = atual.servicoId();
        }
        if (e.tecnicoId() == null) {
            throw new IllegalArgumentException("Escolha o técnico.");
        }
        if ((atual == null || atual.tecnicoId() != e.tecnicoId())
                && ordemService.listarTecnicos().stream().noneMatch(t -> t.id() == e.tecnicoId())) {
            throw new IllegalArgumentException("Escolha um funcionário ativo como técnico.");
        }
        if (e.data() == null) {
            throw new IllegalArgumentException("Informe o dia.");
        }
        if (e.minutos() == null || e.minutos() < 5 || e.minutos() > 1440) {
            throw new IllegalArgumentException("A duração vai de 5 minutos a 24 horas.");
        }
        String endereco = e.visita() ? TextoUtil.limitar(e.endereco(), 300) : null;
        if (e.visita() && endereco == null) {
            throw new IllegalArgumentException("Informe o endereço da visita.");
        }
        BigDecimal km = e.visita() ? e.km() : null;
        if (km != null && (km.signum() < 0 || km.compareTo(MAIOR_KM) > 0)) {
            throw new IllegalArgumentException("Distância inválida.");
        }
        km = km == null ? null : km.setScale(1, RoundingMode.HALF_UP);
        BigDecimal deslocamento = !e.visita() ? BigDecimal.ZERO
                : e.valorDeslocamento() != null ? valor(e.valorDeslocamento()) : calcular(km);
        if (atual != null && atual.cobrado()
                && (!e.visita() || deslocamento.compareTo(atual.valorDeslocamento()) != 0)) {
            throw new IllegalArgumentException("O deslocamento desta visita já foi lançado na ordem. "
                    + "Para mudar o valor, edite a linha na própria ordem.");
        }
        return new Agendamento(atual == null ? 0 : atual.id(), ordemId, null, null, null, e.tecnicoId(), null,
                e.data(), e.inicio(), e.minutos(), e.visita(), endereco, km, Dinheiro.arredondar(deslocamento),
                atual != null && atual.cobrado(), TextoUtil.limitar(e.observacao(), 255), clienteId, servicoId,
                atual == null ? Situacao.MARCADA : atual.situacao());
    }

    /** Ida cobrada: a taxa de visita mais o km, conforme o que estiver configurado. */
    private BigDecimal calcular(BigDecimal km) {
        Configuracao c = repository.configuracao();
        BigDecimal total = c.taxaVisita() == null ? BigDecimal.ZERO : c.taxaVisita();
        if (km != null && c.valorKm() != null) {
            total = total.add(c.valorKm().multiply(km));
        }
        return total;
    }

    private String aviso(Agendamento novo, int id) {
        List<Agendamento> doDia = repository.entre(novo.data(), novo.data()).stream()
                .filter(a -> a.tecnicoId() == novo.tecnicoId() && a.situacao() != Situacao.FALTOU).toList();
        Pessoa pessoa = pessoas().stream().filter(p -> p.id() == novo.tecnicoId()).findFirst().orElse(null);
        int total = doDia.stream().mapToInt(Agendamento::minutos).sum();
        if (pessoa != null && total > pessoa.minutosDia()) {
            return pessoa.nome() + " fica com " + horas(total) + " em " + DIA.format(novo.data())
                    + ", acima do limite de " + horas(pessoa.minutosDia()) + ".";
        }
        boolean choque = novo.inicio() != null && doDia.stream().anyMatch(a -> a.id() != id && a.inicio() != null
                && minuto(a.inicio()) < minuto(novo.inicio()) + novo.minutos()
                && minuto(novo.inicio()) < minuto(a.inicio()) + a.minutos());
        return choque ? "Este horário bate com outro compromisso do profissional." : null;
    }

    private static int minuto(LocalTime hora) {
        return hora.toSecondOfDay() / 60;
    }

    private static String horas(int minutos) {
        return minutos / 60 + "h" + (minutos % 60 == 0 ? "" : String.format("%02d", minutos % 60));
    }

    private void anotar(Agendamento a, int funcionarioId, String feito) {
        // A reserva não tem ordem onde escrever o histórico.
        if (a.ordemId() == null) {
            return;
        }
        ordemRepository.anotar(a.ordemId(), funcionarioId, (a.visita() ? "Visita " : "Horário ") + feito
                + (a.visita() ? "a" : "") + ": " + DIA.format(a.data())
                + (a.inicio() == null ? "" : " às " + a.inicio()));
    }

    /** As que ainda aceitam compromisso. */
    public List<OrdemServico> ordensAbertas() {
        return ordemService.listar().stream().filter(o -> !o.status().encerrada()).toList();
    }
}
