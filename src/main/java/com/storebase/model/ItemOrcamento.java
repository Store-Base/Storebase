package com.storebase.model;

import com.storebase.util.Dinheiro;
import java.math.BigDecimal;

public class ItemOrcamento {

    private int orcamentoId;
    private Produto produto;
    private BigDecimal quantidade = BigDecimal.ZERO;
    private BigDecimal precoUnitario = Dinheiro.ZERO;
    private BigDecimal subtotal = Dinheiro.ZERO;
    private BigDecimal descontoUnitario = Dinheiro.ZERO;

    public ItemOrcamento() {}

    public ItemOrcamento(int orcamentoId, Produto produto, BigDecimal quantidade, BigDecimal precoUnitario) {
        this.orcamentoId = orcamentoId;
        this.produto = produto;
        this.quantidade = quantidade;
        this.precoUnitario = precoUnitario;
        calcularSubtotal();
    }

    public void calcularSubtotal() {
        this.subtotal = Dinheiro.vezes(this.precoUnitario, this.quantidade);
    }

    public int getOrcamentoId() { return orcamentoId; }
    public void setOrcamentoId(int orcamentoId) { this.orcamentoId = orcamentoId; }

    public Produto getProduto() { return produto; }
    public void setProduto(Produto produto) { this.produto = produto; }

    public BigDecimal getQuantidade() { return quantidade; }
    public void setQuantidade(BigDecimal quantidade) { this.quantidade = quantidade; }

    public BigDecimal getPrecoUnitario() { return precoUnitario; }
    public void setPrecoUnitario(BigDecimal precoUnitario) { this.precoUnitario = Dinheiro.aceitar(precoUnitario); }

    /** Preco vezes quantidade, sem tirar o desconto do item. */
    public BigDecimal getSubtotal() { return subtotal; }
    public void setSubtotal(BigDecimal subtotal) { this.subtotal = Dinheiro.aceitar(subtotal); }

    /** Em reais, por unidade. Zero quando o desconto do orcamento e no total. */
    public BigDecimal getDescontoUnitario() { return descontoUnitario; }
    public void setDescontoUnitario(BigDecimal descontoUnitario) { this.descontoUnitario = Dinheiro.aceitar(descontoUnitario); }

    @Override
    public String toString() {
        return "ItemOrcamento{orcamentoId=" + orcamentoId + ", produto=" + produto.getNome()
                + ", quantidade=" + quantidade + ", precoUnitario=" + precoUnitario
                + ", subtotal=" + subtotal + "}";
    }
}
