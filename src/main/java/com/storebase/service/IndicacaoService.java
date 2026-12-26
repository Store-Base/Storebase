package com.storebase.service;

import com.storebase.model.Indicacao;
import com.storebase.model.RecursosVenda;
import com.storebase.repository.IndicacaoRepository;
import com.storebase.util.Dinheiro;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

/**
 * Indicacao de clientes. Quem trouxe ganha credito quando uma compra do indicado fica paga; se ela for cancelada,
 * devolvida ou voltar a ficar em aberto, o credito sai.
 */
@Service
public class IndicacaoService {

    @Autowired
    private IndicacaoRepository repository;

    @Autowired
    private RecursosVendaService recursosService;

    @Autowired
    private CreditoService creditoService;

    @Autowired
    private ClienteService clienteService;

    public List<Indicacao> listar() {
        return repository.listar();
    }

    @Transactional
    public Indicacao registrar(int indicadorId, int indicadoId, int funcionarioId) {
        RecursosVendaService.exigir(recursosService.buscar().indicacao(), "Indicação de clientes");
        if (indicadorId == indicadoId) {
            throw new IllegalArgumentException("Um cliente não indica a si mesmo.");
        }
        clienteService.buscarPorId(indicadorId);
        clienteService.buscarPorId(indicadoId);
        if (repository.travarDoIndicado(indicadoId).isPresent()) {
            throw new IllegalArgumentException("Este cliente já tem quem o indicou.");
        }
        if (repository.jaComprou(indicadoId)) {
            throw new IllegalArgumentException("A indicação vale para cliente novo, e este já comprou.");
        }
        int id = repository.inserir(indicadorId, indicadoId, funcionarioId);
        return repository.buscar(id).orElseThrow();
    }

    @Transactional
    public void excluir(int id) {
        Indicacao indicacao = repository.buscar(id)
                .orElseThrow(() -> new IllegalArgumentException("Indicação não encontrada."));
        if (indicacao.creditadaEm() != null) {
            throw new IllegalArgumentException("O crédito desta indicação já saiu. Ajuste o crédito no cadastro "
                    + "do cliente se precisar.");
        }
        repository.excluir(id);
    }

    /** Chamado sempre que a situacao de uma venda muda. Roda na transacao de quem mudou. */
    public void reavaliar(Integer vendaId, int funcionarioId) {
        if (vendaId == null) {
            return;
        }
        Integer clienteId = repository.clienteDaVenda(vendaId).orElse(null);
        if (clienteId == null) {
            return;
        }
        Indicacao indicacao = repository.travarDoIndicado(clienteId).orElse(null);
        if (indicacao == null) {
            return;
        }
        if (indicacao.creditadaEm() != null) {
            if (vendaId.equals(indicacao.vendaId()) && !repository.vendaPaga(vendaId, indicacao.compraMinima())) {
                estornar(indicacao, funcionarioId);
            }
            return;
        }
        RecursosVenda recursos = recursosService.buscar();
        if (recursos.indicacao() && repository.vendaPaga(vendaId, recursos.indicacaoCompraMinima())) {
            // O que um estorno anterior nao conseguiu tirar e descontado agora.
            BigDecimal valor = recursos.indicacaoValor().subtract(indicacao.naoEstornado()).max(Dinheiro.ZERO);
            if (valor.signum() > 0) {
                creditoService.indicacao(indicacao.indicadorId(), valor, vendaId, funcionarioId,
                        "Indicação de " + indicacao.indicadoNome());
            }
            repository.marcarCreditada(indicacao.id(), vendaId, recursos.indicacaoValor(),
                    recursos.indicacaoCompraMinima());
        }
    }

    private void estornar(Indicacao indicacao, int funcionarioId) {
        BigDecimal retirado = creditoService.retirarIndicacao(indicacao.indicadorId(), indicacao.valor(),
                indicacao.vendaId(), funcionarioId, "Estorno da indicação de " + indicacao.indicadoNome());
        repository.desmarcar(indicacao.id(), indicacao.valor().subtract(retirado));
    }
}
