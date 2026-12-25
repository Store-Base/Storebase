package com.storebase.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** O fechamento de um mes. Fechado, as vendas, contas e movimentos dele ficam so para consulta. */
public final class Fechamento {

    private Fechamento() {}

    public enum Situacao { ABERTO, FECHADO, REABERTO }

    /** @param mes AAAA-MM */
    public record Mes(String mes, Situacao situacao, LocalDateTime fechadoEm, String fechadoPor,
                      LocalDateTime reabertoEm, String reabertoPor, String motivo, int vendas, BigDecimal totalVendas) {
    }

    /** Um lancamento do mes, como entra na foto. */
    public record Linha(String chave, String descricao, BigDecimal valor, String situacao, String tipo) {
    }

    /** @param antes nulo quando o lancamento entrou depois; @param depois nulo quando saiu */
    public record Mudanca(String descricao, Linha antes, Linha depois) {
    }

    public record Detalhe(Mes mes, List<Mudanca> mudancas) {
    }
}
