package com.storebase.model;

import java.math.BigDecimal;
import com.storebase.util.Dinheiro;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class Venda {

    /** Tipo do plano de contas escolhido na tela; nulo, o automatico. So na entrada. */
    private Integer planoContaId;

    /** A venda que se repete de onde este pedido saiu, e a data que a tela mostrava. So na entrada. */
    private Integer repeticaoId;
    private LocalDate repeticaoData;
    /** O cliente vai levar depois, em partes. So na entrada. */
    private boolean retiradaPosterior;
    private LocalDate dataEntrega; // opcional
    private Integer enderecoId;    // nulo e o endereco principal do cliente
    private Pagamento sinal;       // pago na hora; o restante fica a receber na entrega

    private int id;
    private Cliente cliente;
    private Funcionario funcionario;
    private List<ItemVenda> itens;
    private BigDecimal valorTotal = Dinheiro.ZERO;
    private BigDecimal desconto = Dinheiro.ZERO;
    private String formaPagamento;
    private String status;
    private LocalDate data;
    private int parcelas = 1;
    private BigDecimal taxaJuros = Dinheiro.ZERO;
    private String observacoes;
    private BigDecimal impostosSomados = Dinheiro.ZERO; // tributos por fora do preco, dentro do valorTotal
    private BigDecimal creditoUsado = Dinheiro.ZERO;   // parte do total paga com o credito do cliente
    private BigDecimal valorDevolvido = Dinheiro.ZERO; // soma das devolucoes desta venda
    private LocalDateTime canceladaEm; // nulo enquanto a venda vale
    private String canceladaPor;
    private String motivoCancelamento;
    private List<Pagamento> pagamentos = List.of(); // so na venda paga em mais de uma forma
    /** Maquininha e bandeira de cada forma no cartao, escolhidas na venda. Nao volta pela API. */
    @com.fasterxml.jackson.annotation.JsonIgnore
    private List<Cartao.Escolha> cartoes = List.of();
    private BigDecimal valorRecebido; // dinheiro entregue pelo cliente; nulo quando nao informado

    /** Parte da venda paga numa forma. */
    public record Pagamento(String formaPagamento, BigDecimal valor) {
    }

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
        BigDecimal soma = Dinheiro.ZERO;
        for (ItemVenda item : itens) {
            soma = soma.add(item.getSubtotal());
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

    public BigDecimal getValorTotal() { return valorTotal; }
    public void setValorTotal(BigDecimal valorTotal) { this.valorTotal = Dinheiro.aceitar(valorTotal); }

    public BigDecimal getDesconto() { return desconto; }
    public void setDesconto(BigDecimal desconto) { this.desconto = Dinheiro.aceitar(desconto); }

    public String getFormaPagamento() { return formaPagamento; }
    public void setFormaPagamento(String formaPagamento) { this.formaPagamento = formaPagamento; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public LocalDate getData() { return data; }
    public void setData(LocalDate data) { this.data = data; }

    public int getParcelas() { return parcelas; }
    public void setParcelas(int parcelas) { this.parcelas = parcelas > 0 ? parcelas : 1; }

    public BigDecimal getTaxaJuros() { return taxaJuros; }
    public void setTaxaJuros(BigDecimal taxaJuros) { this.taxaJuros = Dinheiro.aceitar(taxaJuros); }

    public String getObservacoes() { return observacoes; }
    public void setObservacoes(String observacoes) { this.observacoes = observacoes; }

    public BigDecimal getImpostosSomados() { return impostosSomados; }
    public void setImpostosSomados(BigDecimal impostosSomados) { this.impostosSomados = Dinheiro.aceitar(impostosSomados); }

    public BigDecimal getCreditoUsado() { return creditoUsado; }
    public void setCreditoUsado(BigDecimal creditoUsado) { this.creditoUsado = Dinheiro.aceitar(creditoUsado); }

    public BigDecimal getValorDevolvido() { return valorDevolvido; }
    public void setValorDevolvido(BigDecimal valorDevolvido) { this.valorDevolvido = Dinheiro.aceitar(valorDevolvido); }

    public LocalDateTime getCanceladaEm() { return canceladaEm; }
    public void setCanceladaEm(LocalDateTime canceladaEm) { this.canceladaEm = canceladaEm; }

    public String getCanceladaPor() { return canceladaPor; }
    public void setCanceladaPor(String canceladaPor) { this.canceladaPor = canceladaPor; }

    public String getMotivoCancelamento() { return motivoCancelamento; }
    public void setMotivoCancelamento(String motivoCancelamento) { this.motivoCancelamento = motivoCancelamento; }

    public List<Pagamento> getPagamentos() { return pagamentos; }
    public void setPagamentos(List<Pagamento> pagamentos) { this.pagamentos = pagamentos == null ? List.of() : pagamentos; }

    public BigDecimal getValorRecebido() { return valorRecebido; }
    public void setValorRecebido(BigDecimal valorRecebido) { this.valorRecebido = valorRecebido == null ? null : Dinheiro.arredondar(valorRecebido); }

    /** A parte paga em dinheiro, sem o credito. */
    @com.fasterxml.jackson.annotation.JsonIgnore
    public BigDecimal getValorEmDinheiro() {
        if (!pagamentos.isEmpty()) {
            return Dinheiro.somar(pagamentos.stream().filter(p -> "DINHEIRO".equals(p.formaPagamento())).toList(),
                    Pagamento::valor);
        }
        if (sinal != null) {
            return "DINHEIRO".equals(sinal.formaPagamento()) ? sinal.valor() : Dinheiro.ZERO;
        }
        return "DINHEIRO".equals(formaPagamento) ? Dinheiro.arredondar(valorTotal.subtract(creditoUsado))
                : Dinheiro.ZERO;
    }

    public BigDecimal getTroco() {
        return valorRecebido == null ? null : Dinheiro.arredondar(valorRecebido.subtract(getValorEmDinheiro()));
    }

    public boolean isCancelada() { return canceladaEm != null; }

    /** O que a venda rendeu, ja sem as devolucoes. Cancelada, nada. */
    public BigDecimal getValorLiquido() {
        return isCancelada() ? Dinheiro.ZERO : Dinheiro.arredondar(valorTotal.subtract(valorDevolvido));
    }

    // Aliases para o frontend (estrutura achatada)
    public BigDecimal getTotal() { return this.valorTotal; }

    public BigDecimal getValorParcela() {
        return Dinheiro.dividir(valorTotal.subtract(creditoUsado), Math.max(parcelas, 1)); // o credito e abatido na hora
    }

    public String getDataHora() { return data != null ? data.toString() : null; }

    public String getClienteNome() {
        return cliente != null ? cliente.getNome() : "Avulso";
    }

    public String getFuncionarioNome() {
        return funcionario != null ? funcionario.getNome() : null;
    }

    public Integer getPlanoContaId() { return planoContaId; }
    public void setPlanoContaId(Integer planoContaId) { this.planoContaId = planoContaId; }

    public List<Cartao.Escolha> getCartoes() {
        return cartoes;
    }

    public void setCartoes(List<Cartao.Escolha> cartoes) {
        this.cartoes = cartoes;
    }

    public Integer getRepeticaoId() { return repeticaoId; }
    public LocalDate getRepeticaoData() { return repeticaoData; }
    public void setRepeticao(Integer id, LocalDate data) {
        this.repeticaoId = id;
        this.repeticaoData = data;
    }

    public LocalDate getDataEntrega() { return dataEntrega; }
    public void setDataEntrega(LocalDate dataEntrega) { this.dataEntrega = dataEntrega; }

    public Integer getEnderecoId() { return enderecoId; }
    public void setEnderecoId(Integer enderecoId) { this.enderecoId = enderecoId; }

    public Pagamento getSinal() { return sinal; }
    public void setSinal(Pagamento sinal) { this.sinal = sinal; }

    public boolean isRetiradaPosterior() { return retiradaPosterior; }
    public void setRetiradaPosterior(boolean retiradaPosterior) { this.retiradaPosterior = retiradaPosterior; }
}
