package com.storebase.model;

import com.storebase.util.Dinheiro;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

public class Cliente {

    private int id;
    private String nome;
    private String cpf;
    private String email;
    private String endereco;
    private List<Venda> historicoCompras;

    // So leitura: o cadastro do cliente nao muda o credito, que tem rota propria.
    private BigDecimal saldoCredito = Dinheiro.ZERO;
    private BigDecimal limiteCredito;

    private boolean ativo = true;

    public boolean isAtivo() {
        return ativo;
    }

    public void setAtivo(boolean ativo) {
        this.ativo = ativo;
    }

    public BigDecimal getSaldoCredito() { return saldoCredito; }
    public void setSaldoCredito(BigDecimal saldoCredito) { this.saldoCredito = Dinheiro.aceitar(saldoCredito); }

    /** Saldo maximo que o cliente pode juntar. Nulo quando nao ha limite. */
    public BigDecimal getLimiteCredito() { return limiteCredito; }
    public void setLimiteCredito(BigDecimal limiteCredito) { this.limiteCredito = limiteCredito; }

    public Cliente() {
        this.historicoCompras = new ArrayList<>();
    }

    public Cliente(String nome, String cpf, String email, String endereco) {
        this.nome = nome;
        this.cpf = cpf;
        this.email = email;
        this.endereco = endereco;
        this.historicoCompras = new ArrayList<>();
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public String getNome() { return nome; }
    public void setNome(String nome) { this.nome = nome; }

    public String getCpf() { return cpf; }
    public void setCpf(String cpf) { this.cpf = cpf; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getEndereco() { return endereco; }
    public void setEndereco(String endereco) { this.endereco = endereco; }

    public List<Venda> getHistoricoCompras() { return historicoCompras; }
    public void setHistoricoCompras(List<Venda> historicoCompras) {
        this.historicoCompras = historicoCompras;
    }

    private String telefone;
    public String getTelefone() { return telefone; }
    public void setTelefone(String telefone) { this.telefone = telefone; }

    private String celular;
    public String getCelular() { return celular; }
    public void setCelular(String celular) { this.celular = celular; }

    // Endereco separado em campos. O texto unico em "endereco" e montado pelo servidor (D22).
    private String cep;
    private String logradouro;
    private String numero;
    private String complemento;
    private String bairro;
    private String cidade;
    private String uf;
    private String codigoIbge;

    public String getCep() { return cep; }
    public void setCep(String cep) { this.cep = cep; }

    public String getLogradouro() { return logradouro; }
    public void setLogradouro(String logradouro) { this.logradouro = logradouro; }

    public String getNumero() { return numero; }
    public void setNumero(String numero) { this.numero = numero; }

    public String getComplemento() { return complemento; }
    public void setComplemento(String complemento) { this.complemento = complemento; }

    public String getBairro() { return bairro; }
    public void setBairro(String bairro) { this.bairro = bairro; }

    public String getCidade() { return cidade; }
    public void setCidade(String cidade) { this.cidade = cidade; }

    public String getUf() { return uf; }
    public void setUf(String uf) { this.uf = uf; }

    public String getCodigoIbge() { return codigoIbge; }
    public void setCodigoIbge(String codigoIbge) { this.codigoIbge = codigoIbge; }

    // Dados fiscais do destinatario.
    private Integer indicadorIe;       // campo indIEDest da NF-e: 1, 2 ou 9
    private String inscricaoEstadual;
    private Boolean orgaoPublico;
    private String atividade;          // COMERCIO, INDUSTRIA, SERVICOS, PRODUTOR_RURAL, CONSUMIDOR ou OUTRA
    private String cnae;               // atividade principal, com 7 digitos
    private String regimeTributario;   // nome em RegimeTributario
    private String finalidadeCompra;   // CONSUMO ou REVENDA
    private String inscricaoMunicipal;

    public Integer getIndicadorIe() { return indicadorIe; }
    public void setIndicadorIe(Integer indicadorIe) { this.indicadorIe = indicadorIe; }

    public String getInscricaoEstadual() { return inscricaoEstadual; }
    public void setInscricaoEstadual(String inscricaoEstadual) { this.inscricaoEstadual = inscricaoEstadual; }

    public Boolean getOrgaoPublico() { return orgaoPublico; }
    public void setOrgaoPublico(Boolean orgaoPublico) { this.orgaoPublico = orgaoPublico; }

    public String getAtividade() { return atividade; }
    public void setAtividade(String atividade) { this.atividade = atividade; }

    public String getCnae() { return cnae; }
    public void setCnae(String cnae) { this.cnae = cnae; }

    public String getRegimeTributario() { return regimeTributario; }
    public void setRegimeTributario(String regimeTributario) { this.regimeTributario = regimeTributario; }

    public String getFinalidadeCompra() { return finalidadeCompra; }
    public void setFinalidadeCompra(String finalidadeCompra) { this.finalidadeCompra = finalidadeCompra; }

    public String getInscricaoMunicipal() { return inscricaoMunicipal; }
    public void setInscricaoMunicipal(String inscricaoMunicipal) { this.inscricaoMunicipal = inscricaoMunicipal; }

    // Relacionamento. Nulo mantem o que estava gravado; texto vazio apaga a data.
    private String dataNascimento;     // aaaa-mm-dd
    private Boolean aceitaMensagens;
    private Integer grupoId;           // so leitura: muda na tela de grupos
    private List<Preferencia> preferencias;

    public String getDataNascimento() { return dataNascimento; }
    public void setDataNascimento(String dataNascimento) { this.dataNascimento = dataNascimento; }

    public Boolean getAceitaMensagens() { return aceitaMensagens; }
    public void setAceitaMensagens(Boolean aceitaMensagens) { this.aceitaMensagens = aceitaMensagens; }

    public Integer getGrupoId() { return grupoId; }
    public void setGrupoId(Integer grupoId) { this.grupoId = grupoId; }

    /** So vem no cadastro aberto. No envio, nulo mantem o que estava gravado. */
    public List<Preferencia> getPreferencias() { return preferencias; }
    public void setPreferencias(List<Preferencia> preferencias) { this.preferencias = preferencias; }

    public record Preferencia(int campoId, String nome, String valor) {
    }

    private String observacoes;
    public String getObservacoes() { return observacoes; }
    public void setObservacoes(String observacoes) { this.observacoes = observacoes; }

    @Override
    public String toString() {
        return "Cliente{id=" + id + ", nome='" + nome + "', cpf='" + cpf
                + "', email='" + email + "'}";
    }
}
