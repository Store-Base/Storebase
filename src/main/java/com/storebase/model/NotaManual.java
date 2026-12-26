package com.storebase.model;

import com.storebase.util.Qtd;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Uma nota preenchida a mao, sem venda por tras. */
public final class NotaManual {

    private NotaManual() {
    }

    public record Item(Integer produtoId, @Qtd BigDecimal quantidade, BigDecimal precoUnitario) {
    }

    /**
     * NF-e ou NFC-e.
     *
     * @param modelo         55 ou 65
     * @param clienteId      obrigatorio na NF-e e quando gera conta a receber
     * @param baixarEstoque  tira os itens do estoque
     * @param gerarConta     lanca o total em Baixa a receber
     */
    public record Produtos(int modelo, Integer clienteId, List<Item> itens, String formaPagamento,
                           boolean baixarEstoque, boolean gerarConta, LocalDate vencimento,
                           NotaFiscal.Emissao emissao) {
    }

    /** NFS-e sem ordem de servico. */
    public record Servicos(Integer clienteId, List<OrdemServico.ItemServico> servicos, boolean gerarConta,
                           LocalDate vencimento) {
    }

    public record Emitida(String chave, int numero, BigDecimal valor) {
    }
}
