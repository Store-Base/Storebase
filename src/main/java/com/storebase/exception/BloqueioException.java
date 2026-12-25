package com.storebase.exception;

import com.storebase.model.Bloqueio;

import java.math.BigDecimal;

/**
 * A acao foi barrada. Sai da transacao, que e desfeita; so depois o pedido e gravado para a tela pedir a liberacao.
 */
public class BloqueioException extends RuntimeException {

    private final Bloqueio.Tipo tipo;
    private final int solicitanteId;
    private final String chave;
    private final BigDecimal valor;
    private final boolean soAviso;

    public BloqueioException(Bloqueio.Tipo tipo, int solicitanteId, String chave, String descricao, BigDecimal valor,
                             boolean soAviso) {
        super(descricao);
        this.tipo = tipo;
        this.solicitanteId = solicitanteId;
        this.chave = chave;
        this.valor = valor;
        this.soAviso = soAviso;
    }

    public Bloqueio.Tipo tipo() { return tipo; }

    public int solicitanteId() { return solicitanteId; }

    public String chave() { return chave; }

    public BigDecimal valor() { return valor; }

    public boolean soAviso() { return soAviso; }
}
