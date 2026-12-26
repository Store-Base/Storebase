package com.storebase.controller;

import static com.storebase.Valores.dec;
import com.storebase.ApiTestBase;
import com.storebase.model.Kardex.Movimento;
import com.storebase.model.OrigemEstoque;
import com.storebase.model.OrigemEstoque.Tipo;
import com.storebase.model.Produto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Historico do estoque (US47) e o kardex. */
class KardexTest extends ApiTestBase {

    private static final String PERIODO = "dataInicio=2026-12-01&dataFim=2026-12-31";
    private static final LocalDate INICIO = LocalDate.of(2026, 12, 1);

    @BeforeEach
    void produtoCadastrado() {
        Produto produto = new Produto("Mouse", "MS-001", dec("100"), dec("55"), null, java.math.BigDecimal.valueOf(8));
        produto.setId(1);
        when(produtoRepository.buscarPorId(1)).thenReturn(Optional.of(produto));
    }

    private static Movimento movimento(Tipo tipo, int quantidade, int saldo) {
        return new Movimento(saldo, LocalDateTime.of(2026, 12, 5, 10, 0), tipo, java.math.BigDecimal.valueOf(quantidade), java.math.BigDecimal.valueOf(saldo), dec("55"), null, null,
                null, null, "Leo", null);
    }

    @Test
    void saldoInicialDoHistoricoNaoContaComoEntrada() throws Exception {
        when(movimentacaoEstoqueRepository.buscarSaldoAntes(1, INICIO)).thenReturn(java.math.BigDecimal.ZERO);
        when(movimentacaoEstoqueRepository.listar(1, INICIO, LocalDate.of(2026, 12, 31))).thenReturn(List.of(
                movimento(Tipo.INICIAL, 10, 10), movimento(Tipo.VENDA, -3, 7), movimento(Tipo.ENTRADA, 5, 12)));

        mvc.perform(get("/relatorios/kardex?produtoId=1&" + PERIODO).header(AUTHORIZATION, token("GERENTE_ESTOQUE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.saldoInicial").value(10))
                .andExpect(jsonPath("$.entradas").value(5))
                .andExpect(jsonPath("$.saidas").value(3))
                .andExpect(jsonPath("$.saldoFinal").value(12))
                .andExpect(jsonPath("$.movimentos[1].tipo").value("VENDA"));
    }

    @Test
    void periodoSemMovimentoMantemOSaldoAnterior() throws Exception {
        when(movimentacaoEstoqueRepository.buscarSaldoAntes(1, INICIO)).thenReturn(java.math.BigDecimal.valueOf(8));

        mvc.perform(get("/relatorios/kardex?produtoId=1&" + PERIODO).header(AUTHORIZATION, token("ADMINISTRADOR")))
                .andExpect(jsonPath("$.saldoInicial").value(8))
                .andExpect(jsonPath("$.saldoFinal").value(8));
    }

    @Test
    void vendedorNaoVeEPeriodoInvertidoERecusado() throws Exception {
        for (String rota : List.of("/relatorios/kardex?produtoId=1&", "/relatorios/movimentacao-estoque?")) {
            mvc.perform(get(rota + PERIODO).header(AUTHORIZATION, token("VENDEDOR")))
                    .andExpect(status().isForbidden());
            mvc.perform(get(rota + "dataInicio=2026-12-31&dataFim=2026-12-01")
                            .header(AUTHORIZATION, token("ADMINISTRADOR")))
                    .andExpect(status().isBadRequest());
        }
    }

    private ResultActions ajustar(String corpo) throws Exception {
        return mvc.perform(post("/estoque/ajuste").header(AUTHORIZATION, token("GERENTE_ESTOQUE"))
                .contentType(MediaType.APPLICATION_JSON).content(corpo));
    }

    @Test
    void ajusteGravaADiferencaParaOEstoqueDoMomento() throws Exception {
        when(produtoRepository.travarEstoque(1)).thenReturn(java.math.BigDecimal.valueOf(6)); // vendeu 2 depois de abrir a tela
        when(produtoRepository.movimentarEstoque(anyInt(), any(), any())).thenReturn(1);

        ajustar("{\"produtoId\":1,\"quantidade\":10,\"motivo\":\" contagem \"}").andExpect(status().isOk());

        verify(produtoRepository).movimentarEstoque(1, java.math.BigDecimal.valueOf(4), OrigemEstoque.de(Tipo.AJUSTE, "contagem"));
    }

    @Test
    void ajusteSemMotivoOuNegativoERecusadoEIgualNaoGravaNada() throws Exception {
        when(produtoRepository.travarEstoque(1)).thenReturn(java.math.BigDecimal.valueOf(8));

        ajustar("{\"produtoId\":1,\"quantidade\":10}").andExpect(status().isBadRequest());
        ajustar("{\"produtoId\":1,\"quantidade\":-1,\"motivo\":\"x\"}").andExpect(status().isBadRequest());
        ajustar("{\"produtoId\":1,\"quantidade\":8,\"motivo\":\"x\"}").andExpect(status().isOk());

        verify(produtoRepository, never()).movimentarEstoque(anyInt(), any(), any());
    }
}
