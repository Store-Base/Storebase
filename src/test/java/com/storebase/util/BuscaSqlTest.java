package com.storebase.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class BuscaSqlTest {

    @Test
    void termoPerdeAcentoEMaiusculaEEscapaCuringas() {
        assertEquals("%acucar%", BuscaSql.contem(" AÇÚCAR "));
        assertEquals("%50\\%\\_a\\\\b%", BuscaSql.contem("50%_a\\b"));
    }

    @Test
    void codigoSoComNumeros() {
        assertEquals(12, BuscaSql.codigo("000012"));
        assertEquals(0, BuscaSql.codigo("MS-12"));
        assertEquals(0, BuscaSql.codigo("99999999999999999999999"));
    }
}
