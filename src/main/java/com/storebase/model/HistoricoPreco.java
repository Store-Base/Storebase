package com.storebase.model;

import com.storebase.util.Dinheiro;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public class HistoricoPreco {

    private int id;
    private int produtoId;
    private BigDecimal precoAnterior = Dinheiro.ZERO;
    private BigDecimal precoNovo = Dinheiro.ZERO;
    private BigDecimal custoAnterior = Dinheiro.ZERO;
    private BigDecimal custoNovo = Dinheiro.ZERO;
    private LocalDateTime dataAlteracao;

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public int getProdutoId() { return produtoId; }
    public void setProdutoId(int produtoId) { this.produtoId = produtoId; }

    public BigDecimal getPrecoAnterior() { return precoAnterior; }
    public void setPrecoAnterior(BigDecimal precoAnterior) { this.precoAnterior = Dinheiro.aceitar(precoAnterior); }

    public BigDecimal getPrecoNovo() { return precoNovo; }
    public void setPrecoNovo(BigDecimal precoNovo) { this.precoNovo = Dinheiro.aceitar(precoNovo); }

    public BigDecimal getCustoAnterior() { return custoAnterior; }
    public void setCustoAnterior(BigDecimal custoAnterior) { this.custoAnterior = Dinheiro.aceitar(custoAnterior); }

    public BigDecimal getCustoNovo() { return custoNovo; }
    public void setCustoNovo(BigDecimal custoNovo) { this.custoNovo = Dinheiro.aceitar(custoNovo); }

    public LocalDateTime getDataAlteracao() { return dataAlteracao; }
    public void setDataAlteracao(LocalDateTime dataAlteracao) { this.dataAlteracao = dataAlteracao; }
}
