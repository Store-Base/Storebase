package com.storebase.controller;

import static com.storebase.Valores.dec;
import com.storebase.ApiTestBase;
import com.storebase.model.Funcionario;
import com.storebase.model.Produto;
import com.storebase.model.Venda;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import java.util.Optional;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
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

/** Regras de pagamento da venda, iguais as do orcamento, e comprovante da venda avulsa. */
class VendaPagamentoTest extends ApiTestBase {

    @BeforeEach
    void produtoDeCemReais() {
        Produto produto = new Produto("Mouse", "MS-001", dec("100"), dec("55"), "Periféricos", java.math.BigDecimal.valueOf(5));
        produto.setId(1);
        when(produtoRepository.buscarPorId(1)).thenReturn(Optional.of(produto));
        when(produtoRepository.movimentarEstoque(anyInt(), any(), any())).thenReturn(1);
    }

    /** Dois produtos de R$ 100, venda avulsa. */
    private ResultActions vender(String campos) throws Exception {
        return mvc.perform(post("/vendas").header(AUTHORIZATION, token("VENDEDOR"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"funcionarioId\":1," + campos + "\"itens\":[{\"produtoId\":1,\"quantidade\":2}]}"));
    }

    @Test
    void vendaAvulsaParceladaComDesconto() throws Exception {
        vender("\"formaPagamento\":\"CARTAO_CREDITO\",\"desconto\":20,\"parcelas\":3,\"taxaJuros\":2,")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.total").value(190.8));

        ArgumentCaptor<Venda> venda = ArgumentCaptor.forClass(Venda.class);
        verify(vendaRepository).inserirPedido(venda.capture());
        assertNull(venda.getValue().getCliente());
        assertEquals(dec("190.80"), venda.getValue().getValorTotal());
        assertEquals(dec("63.60"), venda.getValue().getValorParcela());
    }

    @Test
    void descontoComMuitasCasasEGravadoComDuas() throws Exception {
        vender("\"formaPagamento\":\"PIX\",\"desconto\":6.666666,")
                .andExpect(status().isCreated()).andExpect(jsonPath("$.total").value(193.33));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "'' | Forma de pagamento",
            "\"formaPagamento\":\"CHEQUE\", | Forma de pagamento",
            "\"formaPagamento\":\"PIX\",\"desconto\":200.01, | desconto",
            "\"formaPagamento\":\"PIX\",\"desconto\":-1, | desconto",
            "\"formaPagamento\":\"PIX\",\"parcelas\":2, | parcelados",
            "\"formaPagamento\":\"BOLETO\",\"parcelas\":13, | parcelas",
            "\"formaPagamento\":\"BOLETO\",\"parcelas\":2,\"taxaJuros\":-1, | juros"})
    void recusaCondicaoInvalida(String campos, String mensagem) throws Exception {
        vender(campos).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString(mensagem)));
        verify(vendaRepository, never()).inserirPedido(any());
    }

    @Test
    void comprovanteDeVendaAvulsa() throws Exception {
        Funcionario funcionario = new Funcionario();
        funcionario.setNome("Vinicius");
        Venda venda = new Venda(null, funcionario);
        venda.setId(9);
        when(vendaRepository.buscarPorId(9)).thenReturn(Optional.of(venda));

        mvc.perform(get("/vendas/9/comprovante").header(AUTHORIZATION, token("VENDEDOR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nomeCliente").value("Avulso"));
    }
}
