package com.storebase.backup;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProgramaRestauracaoTest {

    private static final String DO_TEMPO = """
            O pg_restore falhou: pg_restore: error: could not execute query: ERROR:  unrecognized configuration parameter "transaction_timeout"
            Command was: SET transaction_timeout = 0;
            """;

    @Test
    void toleraSoOAjusteQueOServidorAntigoNaoConhece() {
        assertTrue(ProgramaRestauracao.soOTempoDeTransacao(DO_TEMPO + "pg_restore: warning: errors ignored on restore: 1"));
    }

    @Test
    void qualquerOutroErroReprova() {
        String outro = "pg_restore: error: could not execute query: ERROR:  permission denied\n";
        assertFalse(ProgramaRestauracao.soOTempoDeTransacao(DO_TEMPO + outro
                + "pg_restore: warning: errors ignored on restore: 2"));
        // Saida cortada ou erro antes de restaurar: sem o aviso final, nao passa.
        assertFalse(ProgramaRestauracao.soOTempoDeTransacao(DO_TEMPO));
        assertFalse(ProgramaRestauracao.soOTempoDeTransacao("O pg_restore falhou: código 1"));
    }
}
