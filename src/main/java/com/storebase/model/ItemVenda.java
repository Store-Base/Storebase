package com.storebase.model;

import com.storebase.util.Dinheiro;
import java.math.BigDecimal;

public class ItemVenda {

    private Produto produto;
    /** Quando entrou no carrinho: o preco por horario e o daquele momento. Nao e gravado. */
    @com.fasterxml.jackson.annotation.JsonIgnore
    private java.time.LocalDateTime incluidoEm;
    private BigDecimal quantidade = BigDecimal.ZERO;
    private BigDecimal subtotal = Dinheiro.ZERO;
    private BigDecimal descontoUnitario = Dinheiro.ZERO;
    private BigDecimal quantidadeDevolvida = BigDecimal.ZERO;
    private BigDecimal valorDevolvido = Dinheiro.ZERO;
    private String cfop;
    private String cst;
    private BigDecimal impostosSomados = Dinheiro.ZERO;

    public java.time.LocalDateTime getIncluidoEm() { return incluidoEm; }
    public void setIncluidoEm(java.time.LocalDateTime incluidoEm) { this.incluidoEm = incluidoEm; }

    public ItemVenda() {}

    public ItemVenda(Produto produto, BigDecimal quantidade) {
        this.produto = produto;
        this.quantidade = quantidade;
        this.subtotal = Dinheiro.vezes(produto.getPrecoVenda(), quantidade);
    }

    public void calcularSubtotal() {
        this.subtotal = Dinheiro.vezes(produto.getPrecoVenda(), quantidade);
    }

    public Produto getProduto() { return produto; }
    public void setProduto(Produto produto) { this.produto = produto; }

    public BigDecimal getQuantidade() { return quantidade; }
    public void setQuantidade(BigDecimal quantidade) { this.quantidade = quantidade; }

    /** Preco vezes quantidade, sem tirar o desconto do item. */
    public BigDecimal getSubtotal() { return subtotal; }
    public void setSubtotal(BigDecimal subtotal) { this.subtotal = Dinheiro.aceitar(subtotal); }

    /** Em reais, por unidade. Zero quando o desconto da venda e no total. */
    public BigDecimal getDescontoUnitario() { return descontoUnitario; }
    public void setDescontoUnitario(BigDecimal descontoUnitario) { this.descontoUnitario = Dinheiro.aceitar(descontoUnitario); }

    public BigDecimal getQuantidadeDevolvida() { return quantidadeDevolvida; }
    public void setQuantidadeDevolvida(BigDecimal quantidadeDevolvida) { this.quantidadeDevolvida = quantidadeDevolvida; }

    public BigDecimal getValorDevolvido() { return valorDevolvido; }
    public void setValorDevolvido(BigDecimal valorDevolvido) { this.valorDevolvido = Dinheiro.aceitar(valorDevolvido); }

    /** Vale o desta venda, e nao o do produto. Nulo na venda antiga ou sem os dados da loja. */
    public String getCfop() { return cfop; }
    public void setCfop(String cfop) { this.cfop = cfop; }

    /** CST do ICMS ou, no Simples e no MEI, CSOSN. */
    public String getCst() { return cst; }
    public void setCst(String cst) { this.cst = cst; }

    /** Tributos do item que somaram ao total da venda. */
    public BigDecimal getImpostosSomados() { return impostosSomados; }
    public void setImpostosSomados(BigDecimal impostosSomados) { this.impostosSomados = Dinheiro.aceitar(impostosSomados); }

    // Aliases para o frontend
    public String getNomeProduto() { return produto != null ? produto.getNome() : null; }

    public BigDecimal getPrecoUnitario() {
        return quantidade.signum() != 0 ? Dinheiro.dividir(subtotal, quantidade) : Dinheiro.ZERO;
    }

    @Override
    public String toString() {
        return "ItemVenda{produto=" + produto.getNome() + ", quantidade=" + quantidade
                + ", subtotal=" + subtotal + "}";
    }
}
