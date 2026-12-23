package com.storebase.model;

public class EntradaEstoque {

    private int quantidade;
    private String tipo = "entrada";

    private String motivo;

    public EntradaEstoque() {}

    public int getQuantidade() { return quantidade; }
    public void setQuantidade(int quantidade) { this.quantidade = quantidade; }

    public String getMotivo() { return motivo; }
    public void setMotivo(String motivo) { this.motivo = motivo; }

    public String getTipo() { return tipo; }
    public void setTipo(String tipo) { this.tipo = tipo; }
}
