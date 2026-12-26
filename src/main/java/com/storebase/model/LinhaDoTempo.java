package com.storebase.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Um passo da historia de um registro. */
public final class LinhaDoTempo {

    private LinhaDoTempo() {}

    public enum Tipo { ORCAMENTO, ORDEM, VENDA, CONTA, FATURA, PAGAMENTO, ESTORNO, DEVOLUCAO, RETIRADA, NOTA, CANCELAMENTO,
                       PENDENTE, CADASTRO, ALTERACAO, EXCLUSAO, ENVIO }

    /**
     * @param temHora falso quando o sistema so guarda o dia
     * @param detalhe, funcionario e valor podem ser nulos
     */
    public record Evento(LocalDateTime data, boolean temHora, Tipo tipo, String titulo, String detalhe,
                         String funcionario, BigDecimal valor) {
    }
}
