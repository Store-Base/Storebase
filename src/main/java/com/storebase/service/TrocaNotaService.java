package com.storebase.service;

import com.storebase.model.Nfce;
import com.storebase.model.NotaFiscal;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Troca a nota de um pedido de venda: cancela a que vale e emite a do outro modelo, tudo de uma vez. Desde 14/12/2026
 * a NF-e nao pode referenciar a NFC-e (Ajuste SINIEF 29/2026), entao a venda nunca fica com as duas.
 */
@Service
public class TrocaNotaService {

    @Autowired
    private NfeService nfeService;
    @Autowired
    private NfceService nfceService;
    @Autowired
    private EventoFiscalService eventoService;

    /**
     * @param modelo        o que passa a valer: 55 (NF-e) ou 65 (NFC-e)
     * @param justificativa do cancelamento da nota atual
     */
    public record Troca(int modelo, String justificativa, NotaFiscal.Emissao emissao) {
    }

    /** Se a nova nao puder ser emitida, o cancelamento e desfeito junto. */
    @Transactional
    public void trocar(int vendaId, Troca pedido, int funcionarioId) {
        if (pedido.modelo() == 55) {
            Nfce atual = nfceService.buscarPorVenda(vendaId).filter(n -> n.canceladaEm() == null)
                    .orElseThrow(() -> new IllegalArgumentException("Este pedido não tem NFC-e valendo."));
            eventoService.cancelar(atual.chave(), pedido.justificativa(), funcionarioId);
            nfeService.emitirDaVenda(vendaId, pedido.emissao(), funcionarioId);
        } else if (pedido.modelo() == 65) {
            NotaFiscal atual = nfeService.buscarDaVenda(vendaId).filter(n -> n.canceladaEm() == null)
                    .orElseThrow(() -> new IllegalArgumentException("Este pedido não tem NF-e valendo."));
            eventoService.cancelar(atual.chave(), pedido.justificativa(), funcionarioId);
            nfceService.emitir(vendaId, funcionarioId);
        } else {
            throw new IllegalArgumentException("Escolha NF-e ou NFC-e.");
        }
    }
}
