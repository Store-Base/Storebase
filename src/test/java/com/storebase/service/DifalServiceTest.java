package com.storebase.service;

import com.storebase.model.Difal;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DifalServiceTest {

    @Test
    void aliquotaInterestadualSegueAsResolucoesDoSenado() {
        assertEquals("7.00", inter("PR", "BA", 0));
        assertEquals("7.00", inter("SP", "ES", 0));
        assertEquals("12.00", inter("SP", "MG", 0));
        assertEquals("12.00", inter("ES", "BA", 0));
        assertEquals("12.00", inter("BA", "SP", 0));
        assertEquals("4.00", inter("SP", "BA", 1));
        assertEquals("4.00", inter("SP", "BA", 8));
        assertEquals("7.00", inter("SP", "BA", 6));
    }

    @Test
    void aRegraDeNcmMaisLongaGanhaDaGeral() {
        List<Difal.Aliquota> regras = List.of(regra("BA", "", "20.5"), regra("BA", "22", "25"),
                regra("BA", "2203", "27"), regra("SP", "2203", "30"));
        assertEquals("27", DifalService.regra(regras, "BA", "22030000").orElseThrow().interna().toPlainString());
        assertEquals("25", DifalService.regra(regras, "BA", "22040000").orElseThrow().interna().toPlainString());
        assertEquals("20.5", DifalService.regra(regras, "BA", null).orElseThrow().interna().toPlainString());
    }

    private static String inter(String origem, String destino, int mercadoria) {
        return DifalService.interestadual(origem, destino, mercadoria).toPlainString();
    }

    private static Difal.Aliquota regra(String uf, String ncm, String interna) {
        return new Difal.Aliquota(uf, ncm, new BigDecimal(interna), BigDecimal.ZERO, "teste", null);
    }
}
