package com.storebase.service;

import com.storebase.model.Oficina.*;
import com.storebase.model.OrdemServico;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.repository.OficinaRepository;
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
public class OficinaService {
    private final OficinaRepository repo;
    private final EmpresaService empresas;
    private final OrdemServicoService ordens;
    private final AuditoriaService auditoria;
    public OficinaService(OficinaRepository repo, EmpresaService empresas, OrdemServicoService ordens,
                          AuditoriaService auditoria) {
        this.repo = repo; this.empresas = empresas; this.ordens = ordens; this.auditoria = auditoria;
    }

    public List<Veiculo> veiculos() { empresas.conferirOficina(); return repo.veiculos(); }
    public List<ClienteOpcao> clientes() { empresas.conferirOficina(); return repo.clientes(); }
    public List<OrdemServico.Tecnico> tecnicos() { empresas.conferirOficina(); return ordens.listarTecnicos(); }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Painel painel(LocalDate inicio, LocalDate fim) {
        empresas.conferirOficina();
        if (inicio == null || fim == null || inicio.isAfter(fim)) throw erro("Confira o período do histórico.");
        var hoje = LocalDate.now();
        var lista = repo.atendimentos(null, inicio, fim);
        return new Painel(lista, lista.stream().filter(a -> !a.status().encerrada()).count(),
                lista.stream().filter(a -> a.status() == OrdemServico.Status.PRONTA).count(),
                lista.stream().filter(a -> !a.status().encerrada() && a.previsao() != null && a.previsao().isBefore(hoje)).count(),
                lista.stream().filter(a -> !a.status().encerrada() && a.aprovacao() == OrdemServico.Aprovacao.PENDENTE).count(),
                repo.veiculos().stream().filter(Veiculo::revisaoPendente).count());
    }

    public List<Atendimento> historico(int id) {
        empresas.conferirOficina(); buscar(id, false); return repo.atendimentos(id, null, null);
    }

    @Transactional
    public Veiculo cadastrar(EntradaVeiculo e) {
        empresas.conferirOficina();
        var limpa = validar(e);
        if (!repo.clienteAtivo(limpa.clienteId())) throw erro("Cliente ativo não encontrado.");
        try {
            int id = repo.inserirVeiculo(limpa);
            auditoria.registrarCadastro(Entidade.VEICULO_OFICINA, id);
            return buscar(id, false);
        } catch (DuplicateKeyException ex) { throw erro("Já existe um veículo ativo com essa placa."); }
    }

    @Transactional
    public Veiculo atualizar(int id, EntradaVeiculo e) {
        empresas.conferirOficina();
        var limpa = validar(e);
        var v = buscar(id, true);
        if (!Objects.equals(v.revisao(), limpa.revisao())) throw erro("O veículo foi atualizado. Recarregue os dados.");
        if (v.clienteId() != limpa.clienteId() || !v.placa().equals(limpa.placa()))
            throw erro("Cliente e placa são fixos para preservar o histórico. Inative e cadastre outro veículo se necessário.");
        conferirKm(v.km(), limpa.km());
        if (!limpa.ativo() && repo.ocupado(id)) throw erro("Encerre a ordem aberta antes de inativar o veículo.");
        if (limpa.ativo() && !v.ativo() && !repo.clienteAtivo(v.clienteId())) throw erro("Cliente ativo não encontrado.");
        var antes = auditoria.fotografar(Entidade.VEICULO_OFICINA, id);
        try {
            repo.atualizarVeiculo(id, limpa);
        } catch (DuplicateKeyException ex) { throw erro("Já existe um veículo ativo com essa placa."); }
        auditoria.registrar(antes);
        return buscar(id, false);
    }

    /** Um único atendimento aberto por veículo. A OS e a inspeção são gravadas na mesma transação. */
    @Transactional
    public Atendimento receber(EntradaAtendimento e) {
        empresas.conferirOficina();
        if (e == null || e.veiculoId() == null) throw erro("Escolha o veículo.");
        Veiculo v = buscar(e.veiculoId(), true);
        if (!v.ativo() || !repo.clienteAtivo(v.clienteId())) throw erro("Veículo ou cliente inativo.");
        if (repo.ocupado(v.id())) throw erro("Este veículo já possui uma ordem de oficina em aberto.");
        conferirKm(v.km(), e.kmEntrada());
        if (e.combustivel() == null || e.carroceria() == null || e.pneus() == null || e.luzes() == null)
            throw erro("Preencha a vistoria de entrada, inclusive os itens não verificados.");
        String defeito = texto(e.defeito(), 1000, true, "Queixa do cliente");
        String vistoria = texto(e.vistoria(), 1000, false, "Observações da vistoria");
        if ((e.carroceria() == Conferencia.ATENCAO || e.pneus() == Conferencia.ATENCAO || e.luzes() == Conferencia.ATENCAO)
                && vistoria == null) throw erro("Descreva as condições que precisam de atenção.");
        if (e.previsao() != null && e.previsao().isBefore(LocalDate.now())) throw erro("A previsão não pode estar no passado.");
        int usuario = UsuarioAtual.id();
        int ordem = ordens.abrir(new OrdemServico.Entrada(v.clienteId(), v.placa() + " - " + v.marcaModelo(),
                defeito, null, null, e.tecnicoId(), e.previsao(), BigDecimal.ZERO, List.of(), null, null,
                null, OrdemServico.Prioridade.NORMAL, null, null, List.of(), null, null), usuario);
        repo.receber(ordem, v, new EntradaAtendimento(v.id(), e.kmEntrada(), e.combustivel(), e.carroceria(),
                e.pneus(), e.luzes(), vistoria, defeito, e.tecnicoId(), e.previsao()), usuario);
        var antes = auditoria.fotografar(Entidade.VEICULO_OFICINA, v.id());
        repo.atualizarKm(v.id(), e.kmEntrada());
        auditoria.registrar(antes);
        auditoria.registrarCadastro(Entidade.ATENDIMENTO_OFICINA, ordem);
        return atendimento(ordem);
    }

    public Atendimento detalhe(int ordem) { empresas.conferirOficina(); return atendimento(ordem); }
    private Atendimento atendimento(int ordem) {
        return repo.atendimento(ordem).orElseThrow(() -> erro("Atendimento de oficina não encontrado."));
    }
    private Veiculo buscar(int id, boolean travar) {
        return repo.veiculo(id, travar).orElseThrow(() -> erro("Veículo de oficina não encontrado."));
    }

    static EntradaVeiculo validar(EntradaVeiculo e) {
        if (e == null || e.clienteId() == null || e.clienteId() <= 0) throw erro("Escolha o cliente.");
        String placa = e.placa() == null ? "" : e.placa().trim().toUpperCase(Locale.ROOT).replace("-", "").replace(" ", "");
        if (!placa.matches("[A-Z]{3}[0-9][A-Z0-9][0-9]{2}")) throw erro("Placa inválida. Use ABC1234 ou ABC1D23.");
        if (e.ano() != null && (e.ano() < 1900 || e.ano() > LocalDate.now().getYear() + 1)) throw erro("Ano inválido.");
        conferirKm(0, e.km());
        if (e.revisaoKm() != null && (e.revisaoKm() < 0 || e.revisaoKm() > 99999999)) throw erro("Km de revisão inválido.");
        return new EntradaVeiculo(e.clienteId(), placa, texto(e.marcaModelo(), 100, true, "Marca/modelo"), e.ano(),
                e.km(), texto(e.observacoes(), 1000, false, "Observações"), e.revisaoData(), e.revisaoKm(),
                e.ativo() == null || e.ativo(), e.revisao());
    }

    static void conferirKm(int anterior, Integer km) {
        if (km == null || km < anterior || km > 99999999) throw erro("O hodômetro deve ser válido e não pode diminuir.");
    }
    static String texto(String valor, int limite, boolean obrigatorio, String nome) {
        String s = valor == null ? "" : valor.strip();
        if (s.length() > limite || (obrigatorio && s.isEmpty())) throw erro(nome + " inválido.");
        return s.isEmpty() ? null : s;
    }
    private static IllegalArgumentException erro(String mensagem) { return new IllegalArgumentException(mensagem); }
}
