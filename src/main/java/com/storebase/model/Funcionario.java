package com.storebase.model;

import com.storebase.util.Dinheiro;
import java.math.BigDecimal;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.storebase.security.Tela;

import java.util.Set;
import java.util.TreeSet;

public class Funcionario {

    private int id;
    private String nome;
    private String cargo;
    private String login;
    // Entra no cadastro, mas nunca sai nas respostas da API (nem o hash).
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private String senha;
    private BigDecimal salario = Dinheiro.ZERO;
    private boolean ativo = true;
    private Set<Tela> telas; // nulo: as sugeridas do cargo
    private Set<Integer> empresas; // nulo: so a primeira
    // Os dois sao controlados pelo servidor: nao entram nem saem pela API.
    @JsonIgnore
    private boolean trocarSenha;
    @JsonIgnore
    private int versaoSessao;

    public boolean isAtivo() {
        return ativo;
    }

    public void setAtivo(boolean ativo) {
        this.ativo = ativo;
    }

    public Funcionario() {}

    public Funcionario(String nome, String cargo, String login, String senha) {
        this.nome = nome;
        this.cargo = cargo;
        this.login = login;
        this.senha = senha;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public String getNome() { return nome; }
    public void setNome(String nome) { this.nome = nome; }

    public String getCargo() { return cargo; }
    public void setCargo(String cargo) { this.cargo = cargo; }

    public String getLogin() { return login; }
    public void setLogin(String login) { this.login = login; }

    public String getSenha() { return senha; }
    public void setSenha(String senha) { this.senha = senha; }

    public BigDecimal getSalario() { return salario; }
    public void setSalario(BigDecimal salario) { this.salario = Dinheiro.aceitar(salario); }

    /** O administrador sempre tem todas. */
    public Set<Tela> getTelas() {
        return telas == null || "ADMINISTRADOR".equals(cargo) ? Tela.sugeridas(cargo) : telas;
    }
    public void setTelas(Set<Tela> telas) { this.telas = telas; }

    public boolean semTelasInformadas() { return telas == null; }

    /** Em que empresas entra. O administrador entra em todas, marcadas ou nao. */
    public Set<Integer> getEmpresas() {
        return empresas == null ? Set.of(1) : empresas;
    }
    public void setEmpresas(Set<Integer> empresas) { this.empresas = empresas == null ? null : new TreeSet<>(empresas); }

    public boolean semEmpresasInformadas() { return empresas == null; }

    public boolean entraNa(int empresaId) {
        return "ADMINISTRADOR".equals(cargo) || getEmpresas().contains(empresaId);
    }

    /** Senha de demonstracao, publica: so entra no sistema depois de troca-la. */
    public boolean isTrocarSenha() { return trocarSenha; }
    public void setTrocarSenha(boolean trocarSenha) { this.trocarSenha = trocarSenha; }

    /** Muda junto com a senha ou o cargo e derruba os tokens emitidos antes. */
    public int getVersaoSessao() { return versaoSessao; }
    public void setVersaoSessao(int versaoSessao) { this.versaoSessao = versaoSessao; }
}
