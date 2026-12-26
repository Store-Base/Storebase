package com.storebase.model;

import com.storebase.util.Qtd;
import java.math.BigDecimal;
public class EntradaEstoque {

    private BigDecimal quantidade;
    private String tipo = "entrada";

    private String motivo;

    public EntradaEstoque() {}

    public BigDecimal getQuantidade() { return quantidade; }
    public void setQuantidade(@Qtd BigDecimal quantidade) { this.quantidade = quantidade; }

    public String getMotivo() { return motivo; }
    public void setMotivo(String motivo) { this.motivo = motivo; }

    public String getTipo() { return tipo; }
    public void setTipo(String tipo) { this.tipo = tipo; }
}
