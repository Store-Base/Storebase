package com.storebase.model;

import java.math.BigDecimal;
import java.util.List;

/** @param limite saldo maximo que o cliente pode juntar. Nulo quando nao ha limite */
public record CreditoCliente(BigDecimal saldo, BigDecimal limite, List<MovimentoCredito> movimentos) {
}
