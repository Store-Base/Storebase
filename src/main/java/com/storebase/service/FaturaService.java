package com.storebase.service;

import com.storebase.repository.FeriadoRepository;
import com.storebase.model.ContaReceber;
import com.storebase.model.Fatura;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.repository.ContaReceberRepository;
import com.storebase.repository.FaturaRepository;
import com.storebase.util.TextoUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class FaturaService {

    @Autowired
    private FaturaRepository faturaRepository;

    @Autowired
    private ContaReceberRepository contaRepository;

    @Autowired
    private AuditoriaService auditoria;

    public List<Fatura> listar() {
        return faturaRepository.listar();
    }

    @Transactional
    public int gerar(Fatura.Pedido pedido, int funcionarioId) {
        if (pedido.clienteId() == null) {
            throw new IllegalArgumentException("Escolha o cliente.");
        }
        conferirVencimento(pedido.vencimento());
        List<ContaReceber> livres = livres().stream()
                .filter(conta -> conta.clienteId() == pedido.clienteId()).toList();
        if (pedido.contas() != null) {
            Set<Integer> escolhidas = Set.copyOf(pedido.contas());
            livres = livres.stream().filter(conta -> escolhidas.contains(conta.id())).toList();
            if (livres.size() != escolhidas.size()) {
                throw new IllegalArgumentException("Alguma conta já foi paga ou entrou em outra fatura.");
            }
        }
        if (livres.isEmpty()) {
            throw new IllegalArgumentException("O cliente não tem conta em aberto fora de fatura.");
        }
        return criar(pedido.clienteId(), livres, pedido.vencimento(), TextoUtil.limitar(pedido.observacao(), 500),
                funcionarioId);
    }

    /** Uma fatura por cliente com o que vence ate a data. Devolve quantas saíram. */
    @Transactional
    public int gerarEmLote(Fatura.Lote lote, int funcionarioId) {
        if (lote.ate() == null) {
            throw new IllegalArgumentException("Informe até que vencimento juntar.");
        }
        conferirVencimento(lote.vencimento());
        Map<Integer, List<ContaReceber>> porCliente = new LinkedHashMap<>();
        livres().stream().filter(conta -> !conta.vencimento().isAfter(lote.ate()))
                .forEach(conta -> porCliente.computeIfAbsent(conta.clienteId(), id -> new ArrayList<>()).add(conta));
        porCliente.forEach((clienteId, contas) -> criar(clienteId, contas, lote.vencimento(), null, funcionarioId));
        return porCliente.size();
    }

    /** As contas voltam a ficar soltas, com os vencimentos delas. */
    @Transactional
    public void cancelar(int id) {
        Fatura fatura = faturaRepository.buscarPorId(id)
                .orElseThrow(() -> new IllegalArgumentException("Fatura não encontrada com id: " + id));
        if (fatura.cancelada()) {
            throw new IllegalArgumentException("Esta fatura já foi cancelada.");
        }
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.FATURA, id);
        contaRepository.tirarDaFatura(id);
        faturaRepository.cancelar(id);
        auditoria.registrar(antes);
    }

    @Autowired
    private FeriadoRepository feriados;

    private List<ContaReceber> livres() {
        return contaRepository.listar().stream()
                .filter(conta -> conta.faturaId() == null && conta.saldo().signum() > 0).toList();
    }

    private int criar(int clienteId, List<ContaReceber> contas, LocalDate vencimento, String observacao,
                      int funcionarioId) {
        int id = faturaRepository.inserir(clienteId, feriados.diaUtil(vencimento), observacao, funcionarioId);
        contas.forEach(conta -> contaRepository.colocarNaFatura(conta.id(), id));
        return id;
    }

    private static void conferirVencimento(LocalDate vencimento) {
        if (vencimento == null || vencimento.isBefore(LocalDate.now())) {
            throw new IllegalArgumentException("Informe um vencimento de hoje em diante.");
        }
    }
}
