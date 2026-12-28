package com.storebase.model;

import java.math.BigDecimal;
import java.util.List;

/** Quanto cada pessoa lanca em conta a pagar sem precisar de aprovacao. */
public final class AprovacaoConta {

    private AprovacaoConta() {
    }

    /**
     * @param limite          o geral da empresa; nulo, nada precisa de aprovacao
     * @param propriaProibida quem lanca nao aprova a propria conta
     */
    public record Regra(BigDecimal limite, boolean propriaProibida) {

        public static final Regra PADRAO = new Regra(null, true);
    }

    /** O da pessoa vale no lugar do geral. */
    public record Limite(int funcionarioId, String nome, BigDecimal limite) {
    }

    public record Regras(Regra geral, List<Limite> pessoas) {
    }
}
