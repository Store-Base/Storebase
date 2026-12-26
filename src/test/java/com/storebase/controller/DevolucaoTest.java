package com.storebase.controller;

import static com.storebase.Valores.dec;
import com.storebase.ApiTestBase;
import com.storebase.model.Cliente;
import com.storebase.model.Devolucao;
import com.storebase.model.Funcionario;
import com.storebase.model.ItemVenda;
import com.storebase.model.Produto;
import com.storebase.model.Venda;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import java.util.List;
import java.util.Optional;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Devolucao de venda, em dinheiro ou em credito. */
class DevolucaoTest extends ApiTestBase {

    private Venda venda;

    /** 3 mouses de R$ 10 e 1 monitor de R$ 70, com R$ 0,01 de desconto no total: R$ 99,99. */
    @BeforeEach
    void vendaFeita() {
        Cliente cliente = new Cliente("Ana", "1", "a@a.com", "");
        cliente.setId(7);
        when(clienteRepository.buscarPorId(7)).thenReturn(Optional.of(cliente));
        Funcionario vendedor = new Funcionario();
        vendedor.setId(1);
        venda = new Venda(cliente, vendedor);
        venda.setId(30);
        venda.setDesconto(dec("0.01"));
        venda.setValorTotal(dec("99.99"));
        venda.getItens().add(item(1, "Mouse", 10, 3));
        venda.getItens().add(item(2, "Monitor", 70, 1));
        when(vendaRepository.buscarPorId(30)).thenReturn(Optional.of(venda));
        when(devolucaoRepository.inserir(anyInt(), any(), anyInt(), any(), any(), any(), any())).thenReturn(5);
        when(devolucaoRepository.buscarPorId(5)).thenReturn(Optional.of(
                new Devolucao(5, 30, null, "Ana", "1", "Leo", dec("0"), dec("0"), dec("0"), null, List.of())));
        when(creditoRepository.somar(anyInt(), any(), anyBoolean())).thenReturn(1);
        when(produtoRepository.movimentarEstoque(anyInt(), any(), any())).thenReturn(1);
    }

    private static ItemVenda item(int id, String nome, double preco, int quantidade) {
        Produto produto = new Produto(nome, "C-" + id, dec(preco), dec("0"), "Informática", java.math.BigDecimal.valueOf(5));
        produto.setId(id);
        return new ItemVenda(produto, java.math.BigDecimal.valueOf(quantidade));
    }

    private ResultActions devolver(boolean credito, String itens) throws Exception {
        return mvc.perform(post("/devolucoes").header(AUTHORIZATION, token("VENDEDOR"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"vendaId\":30,\"gerarCredito\":" + credito + ",\"itens\":[" + itens + "]}"));
    }

    private static String pedido(int produto, int quantidade, boolean estoque) {
        return "{\"produtoId\":" + produto + ",\"quantidade\":" + quantidade + ",\"voltaEstoque\":" + estoque + "}";
    }

    @Test
    void devolveEmDinheiroEVoltaOEstoque() throws Exception {
        devolver(false, pedido(1, 2, true) + "," + pedido(2, 1, false)).andExpect(status().isCreated());

        verify(devolucaoRepository).travarVenda(30);
        verify(devolucaoRepository).inserir(30, 7, 1, dec("89.99"), dec("0"), dec("0"), null);
        verify(produtoRepository).movimentarEstoque(eq(1), eq(java.math.BigDecimal.valueOf(2)), any());
        verify(produtoRepository, never()).movimentarEstoque(eq(2), any(), any()); // com defeito
        verify(creditoRepository, never()).somar(anyInt(), any(), anyBoolean());
    }

    @Test
    void ultimaParteFechaOTotalDaVenda() throws Exception {
        venda.getItens().get(0).setQuantidadeDevolvida(java.math.BigDecimal.valueOf(2));
        venda.getItens().get(0).setValorDevolvido(dec("20"));
        venda.getItens().get(1).setQuantidadeDevolvida(java.math.BigDecimal.valueOf(1));
        venda.getItens().get(1).setValorDevolvido(dec("69.99"));
        when(devolucaoRepository.somarDinheiro(30)).thenReturn(dec("89.99"));

        devolver(false, pedido(1, 1, true)).andExpect(status().isCreated());
        verify(devolucaoRepository).inserir(30, 7, 1, dec("10"), dec("0"), dec("0"), null);
    }

    @Test
    void geraCreditoDentroDoLimite() throws Exception {
        devolver(true, pedido(1, 1, true)).andExpect(status().isCreated());
        verify(devolucaoRepository).inserir(30, 7, 1, dec("0"), dec("10"), dec("0"), null);
        verify(creditoRepository).somar(7, dec("10"), true);

        when(creditoRepository.somar(7, dec("10"), true)).thenReturn(0);
        devolver(true, pedido(1, 1, true)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("limite")));
    }

    @Test
    void oQueFoiPagoComCreditoNaoViraDinheiro() throws Exception {
        venda.setCreditoUsado(dec("60"));
        devolver(false, pedido(2, 1, true)).andExpect(status().isCreated());
        verify(devolucaoRepository).inserir(30, 7, 1, dec("39.99"), dec("30"), dec("0"), null);
        verify(creditoRepository).somar(7, dec("30"), false);
    }

    @Test
    void vendaAvulsaPedeClienteParaOCredito() throws Exception {
        venda.setCliente(null);
        devolver(true, pedido(1, 1, true)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("não tem cliente")));
        devolver(false, pedido(1, 1, true)).andExpect(status().isCreated());
    }

    @Test
    void recusaQuantidadeProdutoOuPerfilErrado() throws Exception {
        venda.getItens().get(0).setQuantidadeDevolvida(java.math.BigDecimal.valueOf(2));
        devolver(false, pedido(1, 2, true)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("Ainda podem ser devolvidos: 1")));
        devolver(false, pedido(9, 1, true)).andExpect(status().isBadRequest());
        devolver(false, pedido(1, 0, true)).andExpect(status().isBadRequest());
        devolver(false, pedido(2, 1, true) + "," + pedido(2, 1, true)).andExpect(status().isBadRequest());
        devolver(false, "").andExpect(status().isBadRequest());
        verify(devolucaoRepository, never()).inserir(anyInt(), any(), anyInt(), any(), any(), any(), any());
        mvc.perform(get("/devolucoes").header(AUTHORIZATION, token("GERENTE_ESTOQUE")))
                .andExpect(status().isForbidden());
    }

    @Test
    void relatorioSaiLiquidoDasDevolucoes() throws Exception {
        venda.setFormaPagamento("PIX");
        venda.setCreditoUsado(dec("40"));
        venda.setValorDevolvido(dec("69.99"));
        venda.getItens().get(1).setQuantidadeDevolvida(java.math.BigDecimal.valueOf(1));
        when(relatorioRepository.listarVendasPorPeriodo(any(), any())).thenReturn(List.of(venda));

        mvc.perform(get("/relatorios/vendas?dataInicio=2026-12-01&dataFim=2026-12-31")
                        .header(AUTHORIZATION, token("ADMINISTRADOR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalGeral").value(30.0))
                .andExpect(jsonPath("$.devolvido").value(69.99))
                .andExpect(jsonPath("$.itensVendidos").value(3))
                .andExpect(jsonPath("$.porPagamento.CREDITO_DO_CLIENTE").value(30.0))
                .andExpect(jsonPath("$.porPagamento.PIX").value(0.0))
                .andExpect(jsonPath("$.produtos.length()").value(1))
                .andExpect(jsonPath("$.produtos[0].total").value(30.0));
    }
}
