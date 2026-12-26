package com.storebase.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DadosPublicosServiceTest {

    @Test
    void conferirODigitoVerificadorDoIsbn() {
        assertTrue(DadosPublicosService.isbnValido("9788535902778"));
        assertTrue(DadosPublicosService.isbnValido("8535902775"));
        assertTrue(DadosPublicosService.isbnValido("080442957X"));
        assertFalse(DadosPublicosService.isbnValido("9788535902770"));
        assertFalse(DadosPublicosService.isbnValido("7891000104507"));
        assertFalse(DadosPublicosService.isbnValido(""));
    }
}
