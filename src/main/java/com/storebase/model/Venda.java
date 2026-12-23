package com.storebase.model;

import com.storebase.util.Dinheiro;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class Venda {

    private int id;
    private Cliente cliente;
    private Funcionario funcionario;
    private List<ItemVenda> itens;
    private double valorTotal;
    private double desconto;
    private String formaPagamento;
    private String status;
    private LocalDate data;
    private int parcelas = 1;
    private double taxaJuros;
    private String observacoes;
    private double impostosSomados; // tributos por fora do preco, dentro do valorTotal
    private double creditoUsado;   // parte do total paga com o credito do cliente
    private double valorDevolvido; // soma das devolucoes desta venda
    private LocalDateTime canceladaEm; // nulo enquanto a venda vale
    private String canceladaPor;
    private String motivoCancelamento;

    public Venda() {
        this.itens = new ArrayList<>();
        this.data = LocalDate.now();
        this.status = "finalizada";
    }

    public Venda(Cliente cliente, Funcionario funcionario) {
        this.cliente = cliente;
        this.funcionario = funcionario;
        this.itens = new ArrayList<>();
        this.data = LocalDate.now();
        this.status = "finalizada";
    }

    public void adicionarItem(ItemVenda item) {
        itens.add(item);
        calcularTotal();
    }

    public void calcularTotal() {
        double soma = 0;
        for (ItemVenda item : itens) {
            soma += item.getSubtotal();
        }
        this.valorTotal = soma;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public Cliente getCliente() { return cliente; }
    public void setCliente(Cliente cliente) { this.cliente = cliente; }

    public Funcionario getFuncionario() { return funcionario; }
    public void setFuncionario(Funcionario funcionario) { this.funcionario = funcionario; }

    public List<ItemVenda> getItens() { return itens; }
    public void setItens(List<ItemVenda> itens) { this.itens = itens; }

    public double getValorTotal() { return valorTotal; }
    public void setValorTotal(double valorTotal) { this.valorTotal = valorTotal; }

    public double getDesconto() { return desconto; }
    public void setDesconto(double desconto) { this.desconto = desconto; }

    public String getFormaPagamento() { return formaPagamento; }
    public void setFormaPagamento(String formaPagamento) { this.formaPagamento = formaPagamento; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public LocalDate getData() { return data; }
    public void setData(LocalDate data) { this.data = data; }

    public int getParcelas() { return parcelas; }
    public void setParcelas(int parcelas) { this.parcelas = parcelas > 0 ? parcelas : 1; }

    public double getTaxaJuros() { return taxaJuros; }
    public void setTaxaJuros(double taxaJuros) { this.taxaJuros = taxaJuros; }

    public String getObservacoes() { return observacoes; }
    public void setObservacoes(String observacoes) { this.observacoes = observacoes; }

    public double getImpostosSomados() { return impostosSomados; }
    public void setImpostosSomados(double impostosSomados) { this.impostosSomados = impostosSomados; }

    public double getCreditoUsado() { return creditoUsado; }
    public void setCreditoUsado(double creditoUsado) { this.creditoUsado = creditoUsado; }

    public double getValorDevolvido() { return valorDevolvido; }
    public void setValorDevolvido(double valorDevolvido) { this.valorDevolvido = valorDevolvido; }

    public LocalDateTime getCanceladaEm() { return canceladaEm; }
    public void setCanceladaEm(LocalDateTime canceladaEm) { this.canceladaEm = canceladaEm; }

    public String getCanceladaPor() { return canceladaPor; }
    public void setCanceladaPor(String canceladaPor) { this.canceladaPor = canceladaPor; }

    public String getMotivoCancelamento() { return motivoCancelamento; }
    public void setMotivoCancelamento(String motivoCancelamento) { this.motivoCancelamento = motivoCancelamento; }

    public boolean isCancelada() { return canceladaEm != null; }

    /** O que a venda rendeu, ja sem as devolucoes. Cancelada, nada. */
    public double getValorLiquido() { return isCancelada() ? 0 : Dinheiro.arredondar(valorTotal - valorDevolvido); }

    // Aliases para o frontend (estrutura achatada)
    public double getTotal() { return this.valorTotal; }

    public double getValorParcela() {
        return (valorTotal - creditoUsado) / Math.max(parcelas, 1); // o credito e abatido na hora
    }

    public String getDataHora() { return data != null ? data.toString() : null; }

    public String getClienteNome() {
        return cliente != null ? cliente.getNome() : "Avulso";
    }

    public String getFuncionarioNome() {
        return funcionario != null ? funcionario.getNome() : null;
    }
}
