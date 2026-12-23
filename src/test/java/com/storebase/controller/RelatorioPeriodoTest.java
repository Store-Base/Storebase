package com.storebase.controller;

import com.storebase.ApiTestBase;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.LocalDate;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Periodo opcional nos relatorios de clientes e de mais vendidos. */
class RelatorioPeriodoTest extends ApiTestBase {

    private static final LocalDate INICIO = LocalDate.of(1900, 1, 1);
    private static final LocalDate FIM = LocalDate.of(9999, 12, 31);

    @Test
    void semPeriodoValeParaTodasAsVendas() throws Exception {
        String admin = token("ADMINISTRADOR");
        mvc.perform(get("/relatorios/clientes").header(AUTHORIZATION, admin)).andExpect(status().isOk());
        mvc.perform(get("/relatorios/produtos-mais-vendidos").header(AUTHORIZATION, admin)).andExpect(status().isOk());

        verify(relatorioRepository).listarClientesComHistorico(INICIO, FIM);
        verify(relatorioRepository).listarMaisVendidos(10, INICIO, FIM);
    }

    @Test
    void aceitaSoUmaDasDatas() throws Exception {
        mvc.perform(get("/relatorios/clientes?dataInicio=2026-12-01").header(AUTHORIZATION, token("ADMINISTRADOR")))
                .andExpect(status().isOk());

        verify(relatorioRepository).listarClientesComHistorico(LocalDate.of(2026, 12, 1), FIM);
    }

    @ParameterizedTest
    @ValueSource(strings = {"clientes", "produtos-mais-vendidos", "vendas", "produtos", "curva-abc"})
    void recusaPeriodoInvertido(String relatorio) throws Exception {
        mvc.perform(get("/relatorios/" + relatorio + "?dataInicio=2026-12-02&dataFim=2026-12-01")
                        .header(AUTHORIZATION, token("ADMINISTRADOR")))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(relatorioRepository);
    }
}
