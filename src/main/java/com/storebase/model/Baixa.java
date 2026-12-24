package com.storebase.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Pagamento, inteiro ou de parte, de uma conta.
 *
 * @param valor    quanto abate da conta; o dinheiro que muda de mao e valor + juros - desconto
 * @param estornada a baixa lancada por engano continua no historico, sem valer
 * @param automatica feita pela propria venda paga na hora; nao passou pelo caixa como recebimento
 */
public record Baixa(long id, int contaId, LocalDateTime data, BigDecimal valor, BigDecimal juros, BigDecimal desconto,
                    String formaPagamento, String funcionario, boolean estornada,
                    boolean automatica) {

    public BigDecimal dinheiro() {
        return valor.add(juros).subtract(desconto);
    }

    public record Pedido(String formaPagamento, List<Item> itens) {
    }

    /** @param valor nulo paga o saldo inteiro */
    public record Item(int contaId, BigDecimal valor, BigDecimal juros, BigDecimal desconto) {
    }
}
