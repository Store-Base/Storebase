package com.storebase.model;

import java.math.BigDecimal;
import com.storebase.util.Dinheiro;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class Orcamento {

    private int id;
    private BigDecimal valorTotal = Dinheiro.ZERO;
    private String status;
    private int clienteId;
    private int usuarioId;
    private String nomeComprador;
    private String cpfCnpj;
    private String data;
    // Nulos quando nao foram informados: o service completa antes de gravar.
    private Integer validadeDias;
    private BigDecimal desconto;
    private String formaPagamento;
    private Integer parcelas;
    private BigDecimal taxaJuros;
    // Estimativa do dia em que o orcamento foi gravado: a venda convertida calcula de novo.
    private BigDecimal impostosSomados = Dinheiro.ZERO;
    private List<ItemOrcamento> itens;
    private int versao = 1;
    private Integer versaoAprovada; // nula enquanto o cliente nao aprovou o que esta valendo
    // So quando marcado como nao fechado. Entram pelas rotas de venda perdida.
    private String motivoPerda;
    private String observacaoPerda;
    private String perdidoEm;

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
    public BigDecimal somarItens() {
        return Dinheiro.somar(itens, ItemOrcamento::getSubtotal);
    }

    /** A mesma conta da venda. O convertido so muda de total se os impostos mudarem. */
    public void calcularTotal() {
        this.valorTotal = Dinheiro.total(somarItens().add(impostosSomados), desconto, parcelas, taxaJuros);
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public BigDecimal getValorTotal() { return valorTotal; }
    public void setValorTotal(BigDecimal valorTotal) { this.valorTotal = Dinheiro.aceitar(valorTotal); }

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

    public BigDecimal getDesconto() { return desconto; }
    public void setDesconto(BigDecimal desconto) { this.desconto = desconto; }

    public String getFormaPagamento() { return formaPagamento; }
    public void setFormaPagamento(String formaPagamento) { this.formaPagamento = formaPagamento; }

    public Integer getParcelas() { return parcelas; }
    public void setParcelas(Integer parcelas) { this.parcelas = parcelas; }

    public BigDecimal getTaxaJuros() { return taxaJuros; }
    public void setTaxaJuros(BigDecimal taxaJuros) { this.taxaJuros = taxaJuros; }

    public BigDecimal getImpostosSomados() { return impostosSomados; }
    public void setImpostosSomados(BigDecimal impostosSomados) { this.impostosSomados = Dinheiro.aceitar(impostosSomados); }

    public int getVersao() { return versao; }
    public void setVersao(int versao) { this.versao = versao; }
    public Integer getVersaoAprovada() { return versaoAprovada; }
    public void setVersaoAprovada(Integer versaoAprovada) { this.versaoAprovada = versaoAprovada; }

    public String getMotivoPerda() { return motivoPerda; }
    public String getObservacaoPerda() { return observacaoPerda; }
    public String getPerdidoEm() { return perdidoEm; }
    public void setPerda(String motivo, String observacao, String quando) {
        this.motivoPerda = motivo;
        this.observacaoPerda = observacao;
        this.perdidoEm = quando;
    }

    /** Ultimo dia em que o orcamento vale, no formato AAAA-MM-DD. */
    public String getVenceEm() {
        return data == null || validadeDias == null
                ? null : LocalDate.parse(data).plusDays(validadeDias).toString();
    }

    public boolean isVencido() {
        String venceEm = getVenceEm();
        return venceEm != null && LocalDate.parse(venceEm).isBefore(LocalDate.now());
    }

    public BigDecimal getValorParcela() {
        return parcelas == null || parcelas <= 0 ? valorTotal : Dinheiro.dividir(valorTotal, parcelas);
    }

    // Aliases para o frontend
    public BigDecimal getTotal() { return this.valorTotal; }
    public String getClienteNome() { return this.nomeComprador; }
}
