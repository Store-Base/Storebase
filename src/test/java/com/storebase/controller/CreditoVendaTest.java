package com.storebase.controller;

import static com.storebase.Valores.dec;
import com.storebase.ApiTestBase;
import com.storebase.model.Cliente;
import com.storebase.model.MovimentoCredito.Tipo;
import com.storebase.model.Produto;
import com.storebase.model.Venda;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;
import org.mockito.ArgumentCaptor;

import java.util.Optional;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Credito do cliente: gerar, retirar, limitar e gastar na venda. */
class CreditoVendaTest extends ApiTestBase {

    @BeforeEach
    void clienteComCredito() {
        Cliente cliente = new Cliente("Ana", "1", "a@a.com", "");
        cliente.setId(7);
        cliente.setSaldoCredito(dec("80"));
        cliente.setLimiteCredito(dec("100.0"));
        when(clienteRepository.buscarPorId(7)).thenReturn(Optional.of(cliente));
        Produto produto = new Produto("Mouse", "MS-001", dec("100"), dec("55"), "Periféricos", java.math.BigDecimal.valueOf(5));
        produto.setId(1);
        when(produtoRepository.buscarPorId(1)).thenReturn(Optional.of(produto));
        when(produtoRepository.movimentarEstoque(anyInt(), any(), any())).thenReturn(1);
        when(vendaRepository.inserirPedido(any())).thenReturn(30);
        when(creditoRepository.baixar(anyInt(), any())).thenReturn(1);
        when(creditoRepository.somar(anyInt(), any(), anyBoolean())).thenReturn(1);
    }

    /** Dois mouses, R$ 200. */
    private ResultActions vender(String campos) throws Exception {
        return mvc.perform(post("/vendas").header(AUTHORIZATION, token("VENDEDOR"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"funcionarioId\":1," + campos + "\"itens\":[{\"produtoId\":1,\"quantidade\":2}]}"));
    }

    private ResultActions lancar(String cargo, String corpo) throws Exception {
        return mvc.perform(post("/clientes/7/credito").header(AUTHORIZATION, token(cargo))
                .contentType(MediaType.APPLICATION_JSON).content(corpo));
    }

    @Test
    void jurosCorremSoSobreOQueFaltaPagar() throws Exception {
        // 200 - 80 = 120, mais 2% por parcela em 5 vezes: 12 de juros
        vender("\"clienteId\":7,\"creditoUsado\":80,\"formaPagamento\":\"BOLETO\",\"parcelas\":5,\"taxaJuros\":2,")
                .andExpect(status().isCreated()).andExpect(jsonPath("$.total").value(212.0));
        verify(creditoRepository).baixar(7, dec("80"));
        verify(creditoRepository).registrar(7, Tipo.VENDA, dec("-80"), 30, null, 1, null);
    }

    @Test
    void creditoQueCobreTudoDispensaAFormaDePagamento() throws Exception {
        vender("\"clienteId\":7,\"creditoUsado\":200,").andExpect(status().isCreated());
        ArgumentCaptor<Venda> venda = ArgumentCaptor.forClass(Venda.class);
        verify(vendaRepository).inserirPedido(venda.capture());
        assertEquals("CREDITO_DO_CLIENTE", venda.getValue().getFormaPagamento());
        assertEquals(dec("200"), venda.getValue().getValorTotal());
    }

    @Test
    void recusaCreditoSemClienteAcimaDaVendaOuDoSaldo() throws Exception {
        vender("\"creditoUsado\":10,\"formaPagamento\":\"PIX\",").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("cliente")));
        vender("\"clienteId\":7,\"creditoUsado\":200.01,\"formaPagamento\":\"PIX\",")
                .andExpect(status().isBadRequest());
        vender("\"clienteId\":7,\"creditoUsado\":-1,\"formaPagamento\":\"PIX\",")
                .andExpect(status().isBadRequest());
        verify(vendaRepository, never()).inserirPedido(any());

        when(creditoRepository.baixar(7, dec("90"))).thenReturn(0);
        vender("\"clienteId\":7,\"creditoUsado\":90,\"formaPagamento\":\"PIX\",").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("R$ 80,00")));
    }

    @Test
    void soOAdministradorGeraCreditoEDefineLimite() throws Exception {
        lancar("VENDEDOR", "{\"valor\":10}").andExpect(status().isForbidden());
        mvc.perform(put("/clientes/7/credito/limite").header(AUTHORIZATION, token("VENDEDOR"))
                .contentType(MediaType.APPLICATION_JSON).content("{\"limite\":10}")).andExpect(status().isForbidden());
        verifyNoInteractions(creditoRepository);
        mvc.perform(get("/clientes/7/credito").header(AUTHORIZATION, token("VENDEDOR")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.saldo").value(80.0))
                .andExpect(jsonPath("$.limite").value(100.0));

        lancar("ADMINISTRADOR", "{\"valor\":10,\"observacao\":\" Fidelidade \"}").andExpect(status().isOk());
        verify(creditoRepository).somar(7, dec("10"), true);
        verify(creditoRepository).registrar(7, Tipo.MANUAL, dec("10"), null, null, 1, "Fidelidade");
        lancar("ADMINISTRADOR", "{\"valor\":-5}").andExpect(status().isOk());
        verify(creditoRepository).baixar(7, dec("5"));
    }

    @Test
    void recusaCreditoAcimaDoLimite() throws Exception {
        when(creditoRepository.somar(7, dec("30"), true)).thenReturn(0);
        lancar("ADMINISTRADOR", "{\"valor\":30}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("R$ 100,00")));
        lancar("ADMINISTRADOR", "{\"valor\":0}").andExpect(status().isBadRequest());
        verify(creditoRepository, never()).registrar(anyInt(), any(), any(), any(), any(), anyInt(), any());
    }

    @Test
    void naoCadastraFormaComONomeDoCredito() throws Exception {
        mvc.perform(post("/formas-pagamento").header(AUTHORIZATION, token("ADMINISTRADOR"))
                .contentType(MediaType.APPLICATION_JSON).content("{\"nome\":\"Crédito do cliente\"}"))
                .andExpect(status().isBadRequest());
    }
}
