package com.storebase.service;

import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.model.VendaPerdida;
import com.storebase.repository.VendaPerdidaRepository;
import com.storebase.util.Dinheiro;
import com.storebase.util.TextoUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Por que o orcamento nao fechou: os motivos, a marcacao e o relatorio. */
@Service
public class VendaPerdidaService {

    private static final int TAMANHO_NOME = 60;
    private static final int TAMANHO_OBSERVACAO = 500;

    @Autowired
    private VendaPerdidaRepository repository;

    @Autowired
    private OrcamentoService orcamentoService;

    @Autowired
    private AuditoriaService auditoria;

    public List<VendaPerdida.Motivo> motivos() {
        return repository.listarMotivos();
    }

    @Transactional
    public void criarMotivo(String nome) {
        String limpo = conferirNome(nome, 0);
        repository.inserirMotivo(limpo);
    }

    /** Desativado, o motivo sai da escolha e continua nos orcamentos que ja o usam. */
    @Transactional
    public void atualizarMotivo(VendaPerdida.Motivo motivo) {
        buscarMotivo(motivo.id());
        String nome = conferirNome(motivo.nome(), motivo.id());
        repository.atualizarMotivo(new VendaPerdida.Motivo(motivo.id(), nome, motivo.ativo()));
    }

    @Transactional
    public void marcar(int orcamentoId, VendaPerdida.Pedido pedido, int funcionarioId) {
        orcamentoService.buscarPorId(orcamentoId);
        if (pedido == null || pedido.motivoId() == null) {
            throw new IllegalArgumentException("Escolha o motivo.");
        }
        if (!buscarMotivo(pedido.motivoId()).ativo()) {
            throw new IllegalArgumentException("Este motivo foi desativado. Escolha outro.");
        }
        String observacao = TextoUtil.limitar(pedido.observacao(), TAMANHO_OBSERVACAO);
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.ORCAMENTO, orcamentoId);
        if (!repository.marcar(orcamentoId, pedido.motivoId(), observacao, funcionarioId)) {
            throw new IllegalArgumentException("Só um orçamento em aberto pode ser marcado como não fechado.");
        }
        auditoria.registrar(antes);
    }

    @Transactional
    public void reabrir(int orcamentoId) {
        orcamentoService.buscarPorId(orcamentoId);
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.ORCAMENTO, orcamentoId);
        if (!repository.reabrir(orcamentoId)) {
            throw new IllegalArgumentException("Este orçamento não está marcado como não fechado.");
        }
        auditoria.registrar(antes);
    }

    public VendaPerdida.Relatorio relatorio(LocalDate inicio, LocalDate fim) {
        if (inicio.isAfter(fim)) {
            throw new IllegalArgumentException("A data inicial não pode ser depois da final.");
        }
        List<VendaPerdida.Orcamento> perdidos = repository.perdidos(inicio, fim);
        Map<String, List<VendaPerdida.Orcamento>> porMotivo = perdidos.stream()
                .collect(Collectors.groupingBy(VendaPerdida.Orcamento::motivo, LinkedHashMap::new, Collectors.toList()));
        List<VendaPerdida.PorMotivo> motivos = porMotivo.entrySet().stream()
                .map(grupo -> new VendaPerdida.PorMotivo(grupo.getKey(), grupo.getValue().size(), somar(grupo.getValue())))
                .sorted(Comparator.comparing(VendaPerdida.PorMotivo::valor).reversed()
                        .thenComparing(VendaPerdida.PorMotivo::motivo))
                .toList();
        int[] feitos = repository.situacaoDosFeitos(inicio, fim);
        return new VendaPerdida.Relatorio(motivos, perdidos, perdidos.size(), somar(perdidos), feitos[0], feitos[1],
                feitos[2], feitos[0] - feitos[1] - feitos[2]);
    }

    private static BigDecimal somar(List<VendaPerdida.Orcamento> orcamentos) {
        return Dinheiro.somar(orcamentos, VendaPerdida.Orcamento::valor);
    }

    private VendaPerdida.Motivo buscarMotivo(int id) {
        return repository.buscarMotivo(id).orElseThrow(() -> new IllegalArgumentException("Motivo não encontrado."));
    }

    private String conferirNome(String nome, int id) {
        String limpo = TextoUtil.limitar(nome, TAMANHO_NOME);
        if (limpo == null) {
            throw new IllegalArgumentException("Informe o nome do motivo.");
        }
        if (repository.listarMotivos().stream()
                .anyMatch(outro -> outro.id() != id && outro.nome().equalsIgnoreCase(limpo))) {
            throw new IllegalArgumentException("Já existe um motivo com este nome.");
        }
        return limpo;
    }
}
