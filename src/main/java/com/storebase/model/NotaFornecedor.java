package com.storebase.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Como cada fornecedor se saiu no periodo. As notas vao de 0 a 10 e sao nulas quando ha poucos dados.
 */
public record NotaFornecedor(int fornecedorId, String fornecedor, int compras, BigDecimal comprado,
                             BigDecimal devolvido, BigDecimal nota, BigDecimal notaPontualidade,
                             BigDecimal notaPreco, BigDecimal notaDevolucao, BigDecimal aumentoMedio,
                             BigDecimal percentualDevolvido, int noPrazo, List<Entrega> entregas,
                             List<Preco> precos, List<Devolucao> devolucoes) {

    /** @param recebidoEm nulo quando o pedido segue aberto depois da previsao */
    public record Entrega(int pedidoId, LocalDate previsao, LocalDate recebidoEm, int diasDeAtraso) {
    }

    /** Custo por unidade na primeira e na ultima entrada do periodo. */
    public record Preco(String produto, BigDecimal primeiro, LocalDate primeiraData, BigDecimal ultimo,
                        LocalDate ultimaData, BigDecimal variacao) {
    }

    public record Devolucao(int id, LocalDate data, BigDecimal valor, String motivo) {
    }
}
