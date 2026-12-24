package com.storebase.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Um passo da historia de uma venda. */
public final class LinhaDoTempo {

    private LinhaDoTempo() {}

    public enum Tipo { ORCAMENTO, ORDEM, VENDA, CONTA, FATURA, PAGAMENTO, ESTORNO, DEVOLUCAO, NOTA, CANCELAMENTO,
                       PENDENTE }

    /**
     * @param temHora falso quando o sistema so guarda o dia
     * @param detalhe, funcionario e valor podem ser nulos
     */
    public record Evento(LocalDateTime data, boolean temHora, Tipo tipo, String titulo, String detalhe,
                         String funcionario, BigDecimal valor) {
    }
}
