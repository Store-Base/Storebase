package com.storebase.controller;

import com.storebase.ApiTestBase;
import com.storebase.model.Caixa;
import com.storebase.model.Cliente;
import com.storebase.model.ContaPagar;
import com.storebase.model.ContaReceber;
import com.storebase.model.FormaPagamento;
import com.storebase.util.Parcelas;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static com.storebase.Valores.dec;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Debito do cliente, baixas a receber e a pagar e faturas. */
class FinanceiroTest extends ApiTestBase {

    private static final LocalDate HOJE = LocalDate.now();

    private static ContaReceber conta(int id, Integer vendaId, String valor, String pago) {
        return new ContaReceber(id, 7, "Ana", "1", vendaId, null, "Venda no balcao", 1, 1, dec(valor), dec(pago), HOJE,
                HOJE, false);
    }

    @BeforeEach
    void cadastros() {
        Cliente cliente = new Cliente("Ana", "1", "a@a.com", "");
        cliente.setId(7);
        when(clienteRepository.buscarPorId(7)).thenReturn(Optional.of(cliente));
        when(contaReceberRepository.buscarPorId(3)).thenReturn(Optional.of(conta(3, null, "100", "0")));
        when(contaReceberRepository.pagar(anyInt(), any())).thenReturn(1);
        when(contaPagarRepository.pagar(anyInt(), any())).thenReturn(1);
        FormaPagamento fiado = new FormaPagamento("FIADO", "Fiado", 3, true, true, 30);
        when(formaPagamentoRepository.buscar("FIADO")).thenReturn(Optional.of(fiado));
    }

    private ResultActions enviar(String rota, String corpo) throws Exception {
        return mvc.perform(post(rota).header(AUTHORIZATION, token("ADMINISTRADOR"))
                .contentType(MediaType.APPLICATION_JSON).content(corpo));
    }

    @Test
    void aSobraDosCentavosFicaNaUltimaParcela() {
        assertEquals(List.of(dec("33.33"), dec("33.33"), dec("33.34")), Parcelas.dividir(dec("100"), 3));
    }

    @Test
    void lancaDebitoParcelado() throws Exception {
        enviar("/contas-receber", "{\"clienteId\":7,\"descricao\":\"Conserto\",\"valor\":100,\"parcelas\":3,"
                + "\"primeiroVencimento\":\"2030-01-10\"}").andExpect(status().isCreated());
        verify(contaReceberRepository).inserir(7, null, "Conserto", 1, 3, dec("33.33"), LocalDate.of(2030, 1, 10), 1);
        verify(contaReceberRepository).inserir(7, null, "Conserto", 3, 3, dec("33.34"), LocalDate.of(2030, 3, 11), 1);
        verify(contaReceberRepository, times(3)).inserir(anyInt(), isNull(), any(), anyInt(), anyInt(), any(), any(),
                anyInt());

        for (String corpo : List.of("{\"descricao\":\"x\",\"valor\":1}", "{\"clienteId\":7,\"valor\":1}",
                "{\"clienteId\":7,\"descricao\":\"x\",\"valor\":0,\"primeiroVencimento\":\"2030-01-10\"}",
                "{\"clienteId\":7,\"descricao\":\"x\",\"valor\":1}")) {
            enviar("/contas-receber", corpo).andExpect(status().isBadRequest());
        }
    }

    @Test
    void baixaComJurosEDescontoVaiParaOCaixa() throws Exception {
        when(caixaRepository.travarAberto(true)).thenReturn(Optional.of(9));
        enviar("/contas-receber/baixas", "{\"formaPagamento\":\"PIX\",\"itens\":"
                + "[{\"contaId\":3,\"valor\":40,\"juros\":2,\"desconto\":1}]}").andExpect(status().isCreated());
        verify(contaReceberRepository).pagar(3, dec("40"));
        verify(contaReceberRepository).inserirBaixa(eq(3), any(), eq("PIX"), eq(1));
        verify(caixaRepository).movimentar(9, Caixa.Tipo.RECEBIMENTO, "PIX", dec("41"), null, null, 1,
                "Ana: Venda no balcao");
    }

    @Test
    void recusaBaixaErrada() throws Exception {
        for (String itens : List.of("", "{\"contaId\":3,\"valor\":101}", "{\"contaId\":3,\"valor\":0}",
                "{\"contaId\":3,\"juros\":-1}", "{\"contaId\":3},{\"contaId\":3}", "{\"contaId\":9}")) {
            enviar("/contas-receber/baixas", "{\"formaPagamento\":\"PIX\",\"itens\":[" + itens + "]}")
                    .andExpect(status().isBadRequest());
        }
        enviar("/contas-receber/baixas", "{\"formaPagamento\":\"FIADO\",\"itens\":[{\"contaId\":3}]}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message", containsString("a prazo")));
        verify(contaReceberRepository, never()).inserirBaixa(anyInt(), any(), any(), anyInt());
    }

    @Test
    void soCancelaDebitoLancadoAMaoESemRecebimento() throws Exception {
        when(contaReceberRepository.buscarPorId(4)).thenReturn(Optional.of(conta(4, 30, "10", "0")));
        when(contaReceberRepository.buscarPorId(5)).thenReturn(Optional.of(conta(5, null, "10", "1")));
        enviar("/contas-receber/4/cancelar", "").andExpect(status().isBadRequest());
        enviar("/contas-receber/5/cancelar", "").andExpect(status().isBadRequest());
        verify(contaReceberRepository, never()).cancelar(anyInt());
        enviar("/contas-receber/3/cancelar", "").andExpect(status().isNoContent());
        verify(contaReceberRepository).cancelar(3);
    }

    @Test
    void contaAPagarPagaPelaBaixa() throws Exception {
        enviar("/contas-pagar", "{\"descricao\":\"Aluguel\",\"valor\":500,\"primeiroVencimento\":\"2030-01-05\"}")
                .andExpect(status().isCreated());
        verify(contaPagarRepository).inserir(null, null, "Aluguel", 1, 1, dec("500"), LocalDate.of(2030, 1, 5), 1);
        when(contaPagarRepository.buscarPorId(2)).thenReturn(Optional.of(new ContaPagar(2, null, null, null,
                "Aluguel", 1, 1, dec("500"), dec("0"), HOJE, HOJE, false)));
        enviar("/contas-pagar/baixas", "{\"formaPagamento\":\"PIX\",\"itens\":[{\"contaId\":2}]}")
                .andExpect(status().isCreated());
        verify(contaPagarRepository).pagar(2, dec("500"));
    }

    @Test
    void asTelasDoFinanceiroNaoVemLiberadasParaOsCargos() throws Exception {
        for (String cargo : List.of("VENDEDOR", "GERENTE_ESTOQUE")) {
            for (String rota : List.of("/contas-receber", "/contas-pagar", "/faturas")) {
                mvc.perform(get(rota).header(AUTHORIZATION, token(cargo))).andExpect(status().isForbidden());
            }
        }
        for (String rota : List.of("/contas-receber", "/contas-pagar", "/faturas")) {
            mvc.perform(get(rota).header(AUTHORIZATION, token("ADMINISTRADOR"))).andExpect(status().isOk());
        }
    }

    @Test
    void naoExcluiClienteQueDeve() throws Exception {
        when(contaReceberRepository.clienteDeve(7)).thenReturn(true);
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete("/clientes/7")
                        .header(AUTHORIZATION, token("ADMINISTRADOR")))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message", containsString("em aberto")));
        verify(clienteRepository, never()).deletar(anyInt());
    }
}
