package com.storebase.controller;

import static com.storebase.Valores.dec;
import com.storebase.ApiTestBase;
import com.storebase.model.MetasDoMes.Andamento;
import com.storebase.model.MetasDoMes.DoFuncionario;
import com.storebase.model.VendasPeriodo;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** US51 e US52: cada vendedor ve so as proprias vendas e a propria meta. */
class MetasEPeriodoTest extends ApiTestBase {

    private static final YearMonth MES = YearMonth.of(2026, 12);
    private static final LocalDate INICIO = LocalDate.of(2026, 12, 1);
    private static final LocalDate FIM = LocalDate.of(2026, 12, 31);
    private static final String PERIODO = "/dashboard/vendas-periodo?dataInicio=2026-12-01&dataFim=2026-12-31";

    private ResultActions ler(String rota, String cargo) throws Exception {
        return mvc.perform(get(rota).header(AUTHORIZATION, token(cargo)));
    }

    private ResultActions salvar(String corpo) throws Exception {
        when(metaRepository.dosFuncionarios(MES)).thenReturn(List.of(
                new DoFuncionario(2, "Vera", "VENDEDOR", true, null, dec("0"))));
        return mvc.perform(put("/metas/2026-12").header(AUTHORIZATION, token("ADMINISTRADOR"))
                .contentType(MediaType.APPLICATION_JSON).content(corpo));
    }

    @Test
    void oPeriodoSomaOsDiasEOAdministradorVeALoja() throws Exception {
        when(dashboardRepository.getVendasPorDia(eq(INICIO), eq(FIM), isNull())).thenReturn(List.of(
                new VendasPeriodo.Dia(INICIO, 2, dec("100.10")), new VendasPeriodo.Dia(FIM, 1, dec("0.10"))));

        ler(PERIODO, "ADMINISTRADOR").andExpect(status().isOk())
                .andExpect(jsonPath("$.quantidade").value(3))
                .andExpect(jsonPath("$.total").value(100.20))
                .andExpect(jsonPath("$.ticketMedio").value(33.40))
                .andExpect(jsonPath("$.porDia[0].data").value("2026-12-01"));
    }

    @Test
    void oVendedorRecebeSoAsPropriasVendasEOEstoqueNenhuma() throws Exception {
        ler(PERIODO, "VENDEDOR").andExpect(status().isOk()).andExpect(jsonPath("$.ticketMedio").value(0));
        verify(dashboardRepository).getVendasPorDia(INICIO, FIM, 1);
        ler(PERIODO, "GERENTE_ESTOQUE").andExpect(status().isForbidden());
        ler("/dashboard/vendas-periodo?dataInicio=2026-12-02&dataFim=2026-12-01", "VENDEDOR")
                .andExpect(status().isBadRequest());
    }

    @Test
    void oVendedorVeSoAPropriaMeta() throws Exception {
        when(metaRepository.doFuncionario(any(), eq(1))).thenReturn(new Andamento(dec("1000.0"), dec("250")));

        ler("/metas/minha", "VENDEDOR").andExpect(status().isOk())
                .andExpect(jsonPath("$.valor").value(1000))
                .andExpect(jsonPath("$.vendido").value(250));
        ler("/metas/2026-12", "VENDEDOR").andExpect(status().isForbidden());
        verify(metaRepository, never()).dosFuncionarios(any());
    }

    @Test
    void salvarGravaTiraEMantemAsMetas() throws Exception {
        salvar("{\"loja\":5000.555,\"funcionarios\":[{\"id\":2,\"valor\":null}]}").andExpect(status().isNoContent());

        verify(metaRepository).salvar(MES, null, dec("5000.56"));
        verify(metaRepository).excluir(MES, 2);
    }

    @Test
    void metaNegativaFuncionarioDesconhecidoEMesInvalidoSaoRecusados() throws Exception {
        salvar("{\"loja\":-1}").andExpect(status().isBadRequest());
        salvar("{\"funcionarios\":[{\"id\":9,\"valor\":10}]}").andExpect(status().isBadRequest());
        ler("/metas/dezembro", "ADMINISTRADOR").andExpect(status().isBadRequest());
        verify(metaRepository, never()).salvar(any(), anyInt(), any());
    }
}
