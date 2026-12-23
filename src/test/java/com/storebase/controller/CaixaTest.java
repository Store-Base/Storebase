package com.storebase.controller;

import com.storebase.ApiTestBase;
import com.storebase.model.Caixa.Tipo;
import com.storebase.repository.CaixaRepository.Dados;
import com.storebase.repository.CaixaRepository.Soma;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Abertura, reforco, retirada, fechamento e relatorio do caixa (US49). */
class CaixaTest extends ApiTestBase {

    @BeforeEach
    void caixaAberto() {
        Dados aberto = new Dados(5, LocalDateTime.now(), "Ana", 100, null, null, null, null, null);
        when(configuracaoVendaRepository.regimeCaixa()).thenReturn(true);
        when(caixaRepository.buscarAberto()).thenReturn(Optional.of(aberto));
        when(caixaRepository.buscar(5)).thenReturn(Optional.of(aberto));
        when(caixaRepository.travarAberto(false)).thenReturn(Optional.of(5));
        when(caixaRepository.somar(List.of(5))).thenReturn(List.of(
                new Soma(5, Tipo.VENDA, "DINHEIRO", 80), new Soma(5, Tipo.VENDA, "PIX", 300),
                new Soma(5, Tipo.DEVOLUCAO, "DINHEIRO", -30), new Soma(5, Tipo.RETIRADA, "DINHEIRO", -20)));
    }

    private ResultActions enviar(String rota, String corpo) throws Exception {
        return mvc.perform(post(rota).header(AUTHORIZATION, token("VENDEDOR"))
                .contentType(MediaType.APPLICATION_JSON).content(corpo));
    }

    @Test
    void soODinheiroEntraNoEsperado() throws Exception {
        mvc.perform(get("/caixa").header(AUTHORIZATION, token("VENDEDOR"))).andExpect(status().isOk())
                .andExpect(jsonPath("$.caixa.valorEsperado").value(130.0))
                .andExpect(jsonPath("$.caixa.vendasDinheiro").value(80.0))
                .andExpect(jsonPath("$.caixa.devolucoes").value(30.0))
                .andExpect(jsonPath("$.caixa.retiradas").value(20.0))
                .andExpect(jsonPath("$.caixa.diferenca").isEmpty())
                .andExpect(jsonPath("$.caixa.formas[1].forma").value("PIX"))
                .andExpect(jsonPath("$.caixa.formas[1].total").value(300.0));
    }

    @Test
    void fecharGravaOEsperadoEExigeAContagem() throws Exception {
        enviar("/caixa/fechar", "{}").andExpect(status().isBadRequest());
        enviar("/caixa/fechar", "{\"valorContado\":125.5}").andExpect(status().isOk());
        verify(caixaRepository).fechar(5, 130, 125.5, null, 1);
    }

    @Test
    void retiradaPedeMotivoENaoPassaDoDinheiro() throws Exception {
        enviar("/caixa/movimentos", "{\"tipo\":\"RETIRADA\",\"valor\":10}").andExpect(status().isBadRequest());
        enviar("/caixa/movimentos", "{\"tipo\":\"RETIRADA\",\"valor\":130.01,\"motivo\":\"banco\"}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message", containsString("130,00")));
        enviar("/caixa/movimentos", "{\"tipo\":\"VENDA\",\"valor\":10,\"motivo\":\"x\"}").andExpect(status().isBadRequest());
        verify(caixaRepository, never()).movimentar(anyInt(), any(), any(), anyDouble(), any(), any(), anyInt(), any());
        enviar("/caixa/movimentos", "{\"tipo\":\"RETIRADA\",\"valor\":130,\"motivo\":\"banco\"}").andExpect(status().isOk());
        verify(caixaRepository).movimentar(5, Tipo.RETIRADA, "DINHEIRO", -130, null, null, 1, "banco");
    }

    @Test
    void comORegimeDesligadoNaoAbre() throws Exception {
        when(configuracaoVendaRepository.regimeCaixa()).thenReturn(false);
        enviar("/caixa/abrir", "{\"valor\":10}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("desligado")));
        verify(caixaRepository, never()).abrir(anyDouble(), anyInt());
    }

    @Test
    void relatorioSoParaQuemTemATela() throws Exception {
        String rota = "/relatorios/caixa?dataInicio=2026-12-01&dataFim=2026-12-31";
        mvc.perform(get(rota).header(AUTHORIZATION, token("VENDEDOR"))).andExpect(status().isForbidden());
        mvc.perform(get(rota).header(AUTHORIZATION, token("ADMINISTRADOR"))).andExpect(status().isOk())
                .andExpect(jsonPath("$.caixas").isEmpty()).andExpect(jsonPath("$.totais.diferenca").value(0.0));
    }
}
