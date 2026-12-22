package com.storebase.model;

import com.storebase.util.Dinheiro;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class Orcamento {

    private int id;
    private double valorTotal;
    private String status;
    private int clienteId;
    private int usuarioId;
    private String nomeComprador;
    private String cpfCnpj;
    private String data;
    // Nulos quando nao foram informados: o service completa antes de gravar.
    private Integer validadeDias;
    private Double desconto;
    private String formaPagamento;
    private Integer parcelas;
    private Double taxaJuros;
    // Estimativa do dia em que o orcamento foi gravado: a venda convertida calcula de novo.
    private double impostosSomados;
    private List<ItemOrcamento> itens;

    public Orcamento() {
        this.status = "aberto";
        this.itens = new ArrayList<>();
    }

    public Orcamento(int clienteId, int usuarioId, String nomeComprador, String cpfCnpj) {
        this.clienteId = clienteId;
        this.usuarioId = usuarioId;
        this.nomeComprador = nomeComprador;
        this.cpfCnpj = cpfCnpj;
        this.status = "aberto";
        this.itens = new ArrayList<>();
    }

    /** Soma dos itens, sem desconto nem juros. */
    public double somarItens() {
        return Dinheiro.arredondar(itens.stream().mapToDouble(ItemOrcamento::getSubtotal).sum());
    }

    /** A mesma conta da venda. O convertido so muda de total se os impostos mudarem. */
    public void calcularTotal() {
        this.valorTotal = Dinheiro.total(somarItens() + impostosSomados, desconto, parcelas, taxaJuros);
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public double getValorTotal() { return valorTotal; }
    public void setValorTotal(double valorTotal) { this.valorTotal = valorTotal; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public int getClienteId() { return clienteId; }
    public void setClienteId(int clienteId) { this.clienteId = clienteId; }

    public int getUsuarioId() { return usuarioId; }
    public void setUsuarioId(int usuarioId) { this.usuarioId = usuarioId; }

    public String getNomeComprador() { return nomeComprador; }
    public void setNomeComprador(String nomeComprador) { this.nomeComprador = nomeComprador; }

    public String getCpfCnpj() { return cpfCnpj; }
    public void setCpfCnpj(String cpfCnpj) { this.cpfCnpj = cpfCnpj; }

    public List<ItemOrcamento> getItens() { return itens; }
    public void setItens(List<ItemOrcamento> itens) { this.itens = itens; }

    public String getData() { return data; }
    public void setData(String data) { this.data = data; }

    public Integer getValidadeDias() { return validadeDias; }
    public void setValidadeDias(Integer validadeDias) { this.validadeDias = validadeDias; }

    public Double getDesconto() { return desconto; }
    public void setDesconto(Double desconto) { this.desconto = desconto; }

    public String getFormaPagamento() { return formaPagamento; }
    public void setFormaPagamento(String formaPagamento) { this.formaPagamento = formaPagamento; }

    public Integer getParcelas() { return parcelas; }
    public void setParcelas(Integer parcelas) { this.parcelas = parcelas; }

    public Double getTaxaJuros() { return taxaJuros; }
    public void setTaxaJuros(Double taxaJuros) { this.taxaJuros = taxaJuros; }

    public double getImpostosSomados() { return impostosSomados; }
    public void setImpostosSomados(double impostosSomados) { this.impostosSomados = impostosSomados; }

    /** Ultimo dia em que o orcamento vale, no formato AAAA-MM-DD. */
    public String getVenceEm() {
        return data == null || validadeDias == null
                ? null : LocalDate.parse(data).plusDays(validadeDias).toString();
    }

    public boolean isVencido() {
        String venceEm = getVenceEm();
        return venceEm != null && LocalDate.parse(venceEm).isBefore(LocalDate.now());
    }

    public double getValorParcela() {
        return parcelas == null ? valorTotal : valorTotal / parcelas;
    }

    // Aliases para o frontend
    public double getTotal() { return this.valorTotal; }
    public String getClienteNome() { return this.nomeComprador; }
}
