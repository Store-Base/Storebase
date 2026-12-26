package com.storebase.controller;

import static com.storebase.Valores.dec;
import com.storebase.ApiTestBase;
import com.storebase.model.Cliente;
import com.storebase.model.ItemVenda;
import com.storebase.model.MovimentoCredito.Tipo;
import com.storebase.model.OrigemEstoque;
import com.storebase.model.Produto;
import com.storebase.model.Venda;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Cancelamento de venda (US48). */
class CancelamentoVendaTest extends ApiTestBase {

    private Venda venda;

    @BeforeEach
    void vendaFeita() {
        Cliente cliente = new Cliente("Ana", "1", "a@a.com", "");
        cliente.setId(7);
        venda = new Venda(cliente, funcionario("VENDEDOR"));
        venda.setId(30);
        venda.setValorTotal(dec("100"));
        venda.setCreditoUsado(dec("40"));
        venda.setFormaPagamento("DINHEIRO");
        Produto produto = new Produto("Mouse", "MS-001", dec("50"), dec("0"), null, java.math.BigDecimal.valueOf(5));
        produto.setId(1);
        venda.getItens().add(new ItemVenda(produto, java.math.BigDecimal.valueOf(2)));
        when(vendaRepository.buscarPorId(30)).thenReturn(Optional.of(venda));
        when(creditoRepository.somar(7, dec("40"), false)).thenReturn(1);
        when(produtoRepository.movimentarEstoque(anyInt(), any(), any())).thenReturn(1);
    }

    private ResultActions cancelar(String cargo, String corpo) throws Exception {
        return mvc.perform(post("/vendas/30/cancelar").header(AUTHORIZATION, token(cargo))
                .contentType(MediaType.APPLICATION_JSON).content(corpo));
    }

    @Test
    void devolveOEstoqueEOCreditoComOMotivo() throws Exception {
        cancelar("ADMINISTRADOR", "{\"motivo\":\" cliente desistiu \"}").andExpect(status().isOk());

        InOrder ordem = inOrder(devolucaoRepository, vendaRepository);
        ordem.verify(devolucaoRepository).travarVenda(30);
        ordem.verify(vendaRepository).buscarPorId(30);
        ordem.verify(vendaRepository).cancelar(30, 1, "cliente desistiu");
        verify(produtoRepository).movimentarEstoque(1, java.math.BigDecimal.valueOf(2), OrigemEstoque.cancelamento(30, "cliente desistiu"));
        verify(creditoRepository).registrar(7, Tipo.CANCELAMENTO, dec("40"), 30, null, 1, null);
    }

    @Test
    void soOAdministradorCancelaEComMotivo() throws Exception {
        cancelar("VENDEDOR", "{\"motivo\":\"x\"}").andExpect(status().isForbidden());
        cancelar("ADMINISTRADOR", "{\"motivo\":\"  \"}").andExpect(status().isBadRequest());
        verify(vendaRepository, never()).cancelar(anyInt(), anyInt(), any());
    }

    @Test
    void recusaVendaComDevolucaoOuJaCancelada() throws Exception {
        venda.getItens().get(0).setQuantidadeDevolvida(java.math.BigDecimal.valueOf(1));
        cancelar("ADMINISTRADOR", "{\"motivo\":\"x\"}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("devolução")));
        venda.getItens().get(0).setQuantidadeDevolvida(java.math.BigDecimal.valueOf(0));
        venda.setCanceladaEm(LocalDateTime.now());
        cancelar("ADMINISTRADOR", "{\"motivo\":\"x\"}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("já foi cancelado")));
        verify(vendaRepository, never()).cancelar(anyInt(), anyInt(), any());
        verify(produtoRepository, never()).movimentarEstoque(anyInt(), any(), any());
    }

    @Test
    void canceladaNaoAceitaDevolucaoNemSomaNaReceita() throws Exception {
        venda.setCanceladaEm(LocalDateTime.now());
        mvc.perform(post("/devolucoes").header(AUTHORIZATION, token("VENDEDOR"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"vendaId\":30,\"itens\":[{\"produtoId\":1,\"quantidade\":1,\"voltaEstoque\":true}]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("cancelado")));

        when(vendaRepository.listarTodas()).thenReturn(List.of(venda));
        mvc.perform(get("/vendas").header(AUTHORIZATION, token("ADMINISTRADOR")))
                .andExpect(jsonPath("$.vendas.length()").value(1))
                .andExpect(jsonPath("$.vendas[0].cancelada").value(true))
                .andExpect(jsonPath("$.totalVendas").value(0))
                .andExpect(jsonPath("$.receitaPeriodo").value(0.0));
    }
}
