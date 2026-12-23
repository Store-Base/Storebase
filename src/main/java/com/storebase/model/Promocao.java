package com.storebase.model;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Preco que vale no lugar do de venda entre duas datas, com as duas incluidas.
 * No PUT do produto, os tres campos nulos tiram a promocao.
 */
public record Promocao(BigDecimal preco, LocalDate inicio, LocalDate fim) {

    public boolean vazia() {
        return preco == null && inicio == null && fim == null;
    }

    public boolean incompleta() {
        return preco == null || inicio == null || fim == null;
    }

    public boolean vigenteEm(LocalDate dia) {
        return !dia.isBefore(inicio) && !dia.isAfter(fim);
    }

    public boolean encerradaEm(LocalDate dia) {
        return dia.isAfter(fim);
    }
}
