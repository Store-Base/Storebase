package com.storebase.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;

public class Funcionario {

    private int id;
    private String nome;
    private String cargo;
    private String login;
    // Entra no cadastro, mas nunca sai nas respostas da API (nem o hash).
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private String senha;
    private double salario;
    private boolean ativo = true;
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

    public double getSalario() { return salario; }
    public void setSalario(double salario) { this.salario = salario; }

    /** Senha de demonstracao, publica: so entra no sistema depois de troca-la. */
    public boolean isTrocarSenha() { return trocarSenha; }
    public void setTrocarSenha(boolean trocarSenha) { this.trocarSenha = trocarSenha; }

    /** Muda junto com a senha ou o cargo e derruba os tokens emitidos antes. */
    public int getVersaoSessao() { return versaoSessao; }
    public void setVersaoSessao(int versaoSessao) { this.versaoSessao = versaoSessao; }
}
