package com.storebase.model;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Quanto o cliente pagou por um produto num pedido anterior. */
public record PrecoPago(int produtoId, int vendaId, LocalDate data, BigDecimal quantidade, BigDecimal preco) {
}
