package com.storebase.model;

/**
 * Tributos cobrados por fora, que podem somar ao total da nota. ICMS proprio, PIS e Cofins nunca
 * somam, porque ja estao dentro do preco.
 */
public enum Tributo {
    IPI, ICMS_ST, CBS, IBS, IS
}
