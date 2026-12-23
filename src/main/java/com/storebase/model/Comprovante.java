package com.storebase.model;

import com.storebase.util.Dinheiro;
import java.math.BigDecimal;
import java.util.List;

public class Comprovante {

    private int numeroVenda;
    private String data;
    private String nomeCliente;
    private String nomeFuncionario;
    private List<ItemVenda> itens;
    private BigDecimal desconto = Dinheiro.ZERO;
    private BigDecimal valorTotal = Dinheiro.ZERO;
    private String formaPagamento;
    private boolean cancelada;

    public Comprovante() {}

    public boolean isCancelada() { return cancelada; }
    public void setCancelada(boolean cancelada) { this.cancelada = cancelada; }

    public int getNumeroVenda() { return numeroVenda; }
    public void setNumeroVenda(int numeroVenda) { this.numeroVenda = numeroVenda; }

    public String getData() { return data; }
    public void setData(String data) { this.data = data; }

    public String getNomeCliente() { return nomeCliente; }
    public void setNomeCliente(String nomeCliente) { this.nomeCliente = nomeCliente; }

    public String getNomeFuncionario() { return nomeFuncionario; }
    public void setNomeFuncionario(String nomeFuncionario) { this.nomeFuncionario = nomeFuncionario; }

    public List<ItemVenda> getItens() { return itens; }
    public void setItens(List<ItemVenda> itens) { this.itens = itens; }

    public BigDecimal getDesconto() { return desconto; }
    public void setDesconto(BigDecimal desconto) { this.desconto = Dinheiro.aceitar(desconto); }

    public BigDecimal getValorTotal() { return valorTotal; }
    public void setValorTotal(BigDecimal valorTotal) { this.valorTotal = Dinheiro.aceitar(valorTotal); }

    public String getFormaPagamento() { return formaPagamento; }
    public void setFormaPagamento(String formaPagamento) { this.formaPagamento = formaPagamento; }
}
