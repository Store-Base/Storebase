package com.storebase.model;

import java.util.List;

/** @param limite saldo maximo que o cliente pode juntar. Nulo quando nao ha limite */
public record CreditoCliente(double saldo, Double limite, List<MovimentoCredito> movimentos) {
}
