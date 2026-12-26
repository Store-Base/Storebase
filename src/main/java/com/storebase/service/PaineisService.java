package com.storebase.service;

import com.storebase.model.Paineis.Item;
import com.storebase.model.Paineis.LucroCliente;
import com.storebase.model.Paineis.Motivo;
import com.storebase.model.Paineis.PainelTv;
import com.storebase.model.Paineis.Regiao;
import com.storebase.model.Paineis.RelatorioDevolucoes;
import com.storebase.repository.MetaRepository;
import com.storebase.repository.PaineisRepository;
import com.storebase.util.TextoUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

@Service
public class PaineisService {

    @Autowired
    private PaineisRepository repository;

    @Autowired
    private MetaRepository metaRepository;

    public List<Regiao> regioes(LocalDate inicio, LocalDate fim) {
        conferir(inicio, fim);
        return repository.regioes(inicio, fim);
    }

    public List<LucroCliente> lucroPorCliente(LocalDate inicio, LocalDate fim) {
        conferir(inicio, fim);
        return repository.lucroPorCliente(inicio, fim);
    }

    public RelatorioDevolucoes devolucoes(LocalDate inicio, LocalDate fim) {
        conferir(inicio, fim);
        return new RelatorioDevolucoes(repository.devolucoesPorMotivo(inicio, fim),
                repository.devolucoesPorProduto(inicio, fim), repository.devolucoesPorFornecedor(inicio, fim));
    }

    public List<Motivo> motivos() {
        return repository.motivos();
    }

    @Transactional
    public List<Motivo> incluirMotivo(String nome) {
        repository.inserirMotivo(nomeValido(0, nome));
        return repository.motivos();
    }

    @Transactional
    public List<Motivo> atualizarMotivo(int id, Motivo dados) {
        repository.motivo(id).orElseThrow(() -> new IllegalArgumentException("Motivo não encontrado."));
        repository.atualizarMotivo(id, nomeValido(id, dados.nome()), dados.ativo());
        return repository.motivos();
    }

    /** Grava o motivo da devolucao que acabou de entrar. Sem escolha, fica como nao informado. */
    public void classificar(int devolucaoId, Integer motivoId) {
        if (motivoId == null) {
            return;
        }
        repository.motivo(motivoId).filter(Motivo::ativo)
                .orElseThrow(() -> new IllegalArgumentException("Escolha um motivo de devolução ativo."));
        repository.classificarDevolucao(devolucaoId, motivoId);
    }

    public PainelTv painelTv() {
        LocalDate hoje = LocalDate.now();
        LocalDate mes = hoje.withDayOfMonth(1);
        Item dia = repository.total(hoje, hoje);
        Item noMes = repository.total(mes, hoje);
        return new PainelTv(dia.quantidade().intValue(), dia.total(), noMes.quantidade().intValue(), noMes.total(),
                metaRepository.daLoja(YearMonth.from(hoje)).valor(), repository.produtosMaisVendidos(mes, hoje),
                repository.vendedores(mes, hoje), repository.vendasPorHora(hoje, hoje), repository.estoqueBaixo(),
                repository.ordens("ABERTA", "EM_ANDAMENTO", "AGUARDANDO"), repository.ordens("PRONTA"));
    }

    private String nomeValido(int id, String informado) {
        String nome = TextoUtil.limitar(informado, 60);
        if (nome == null) {
            throw new IllegalArgumentException("Informe o nome do motivo.");
        }
        if (repository.motivos().stream().anyMatch(m -> m.id() != id && m.nome().equalsIgnoreCase(nome))) {
            throw new IllegalArgumentException("Já existe um motivo com este nome.");
        }
        return nome;
    }

    private static void conferir(LocalDate inicio, LocalDate fim) {
        if (fim.isBefore(inicio)) {
            throw new IllegalArgumentException("A data final vem depois da inicial.");
        }
    }
}
