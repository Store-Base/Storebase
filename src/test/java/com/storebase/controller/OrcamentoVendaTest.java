package com.storebase.controller;

import static com.storebase.Valores.dec;
import com.storebase.ApiTestBase;
import com.storebase.model.ItemOrcamento;
import com.storebase.model.Orcamento;
import com.storebase.model.Produto;
import com.storebase.model.Venda;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** CT36 e CT38: validade, desconto, preco e pagamento do orcamento ate a venda. */
class OrcamentoVendaTest extends ApiTestBase {

    @BeforeEach
    void produtoComPrecoAlteradoDepoisDoOrcamento() {
        Produto produto = new Produto("Mouse", "MS-001", dec("150"), dec("55"), "Periféricos", java.math.BigDecimal.valueOf(50));
        produto.setId(1);
        when(produtoRepository.buscarPorId(1)).thenReturn(Optional.of(produto));
        when(produtoRepository.movimentarEstoque(anyInt(), any(), any())).thenReturn(1);
    }

    /** Orcamento 5 gravado hoje, com um item. */
    private Orcamento gravado(int quantidade, double preco) {
        Produto produto = new Produto();
        produto.setId(1);
        Orcamento orcamento = new Orcamento(2, 1, "Maria", "52998224725");
        orcamento.setId(5);
        orcamento.setData(LocalDate.now().toString());
        orcamento.setValidadeDias(7);
        orcamento.setDesconto(dec("0.0"));
        orcamento.setFormaPagamento("PIX");
        orcamento.setParcelas(1);
        orcamento.setTaxaJuros(dec("0.0"));
        orcamento.setItens(new ArrayList<>(List.of(new ItemOrcamento(5, produto, java.math.BigDecimal.valueOf(quantidade), dec(preco)))));
        when(orcamentoRepository.buscarPorId(5)).thenReturn(Optional.of(orcamento));
        return orcamento;
    }

    private ResultActions converter() throws Exception {
        return mvc.perform(post("/orcamentos/5/converter").header(AUTHORIZATION, token("VENDEDOR")));
    }

    private Venda vendaGravada() {
        ArgumentCaptor<Venda> venda = ArgumentCaptor.forClass(Venda.class);
        verify(vendaRepository).inserirPedido(venda.capture());
        return venda.getValue();
    }

    private ResultActions criar(String campos) throws Exception {
        return mvc.perform(post("/orcamentos").header(AUTHORIZATION, token("VENDEDOR"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"clienteId\":2,\"clienteNome\":\"Maria\",\"usuarioId\":1," + campos
                        + "\"itens\":[{\"produtoId\":1,\"quantidade\":3,\"precoUnitario\":100}]}"));
    }

    private Orcamento orcamentoCriado() {
        ArgumentCaptor<Orcamento> orcamento = ArgumentCaptor.forClass(Orcamento.class);
        verify(orcamentoRepository).inserirOrcamento(orcamento.capture());
        return orcamento.getValue();
    }

    @Test
    void conversaoMantemPrecoEDescontoDoOrcamento() throws Exception {
        gravado(1, 100).setDesconto(dec("10.0"));

        converter().andExpect(status().isCreated())
                .andExpect(jsonPath("$.total").value(90.0))
                .andExpect(jsonPath("$.itens[0].precoUnitario").value(100.0));

        assertEquals(dec("90"), vendaGravada().getValorTotal());
        assertEquals(dec("10"), vendaGravada().getDesconto());
        verify(orcamentoRepository).atualizarStatus(5, "convertido");
    }

    @Test
    void conversaoMantemPagamentoETotalDoOrcamento() throws Exception {
        Orcamento orcamento = gravado(3, 100);
        orcamento.setFormaPagamento("CARTAO_CREDITO");
        orcamento.setParcelas(3);
        orcamento.setTaxaJuros(dec("2.5"));
        orcamento.calcularTotal();

        converter().andExpect(status().isCreated());

        Venda venda = vendaGravada();
        assertEquals("CARTAO_CREDITO", venda.getFormaPagamento());
        assertEquals(3, venda.getParcelas());
        assertEquals(dec("322.5"), venda.getValorTotal());
        assertEquals(orcamento.getValorTotal(), venda.getValorTotal());
    }

    @Test
    void orcamentoValeAteOUltimoDia() throws Exception {
        gravado(1, 100).setData(LocalDate.now().minusDays(7).toString());

        converter().andExpect(status().isCreated());
    }

    @Test
    void orcamentoVencidoNaoConverte() throws Exception {
        gravado(1, 100).setData(LocalDate.now().minusDays(8).toString());

        mvc.perform(get("/orcamentos/5").header(AUTHORIZATION, token("VENDEDOR")))
                .andExpect(jsonPath("$.vencido").value(true))
                .andExpect(jsonPath("$.venceEm").value(LocalDate.now().minusDays(1).toString()));
        converter().andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("vencido")));
        verify(vendaRepository, never()).inserirPedido(any());
        verify(orcamentoRepository, never()).atualizarStatus(anyInt(), anyString());
    }

    @Test
    void criarSemCondicoesUsaOPadraoEIgnoraOTotalEnviado() throws Exception {
        criar("\"total\":1,").andExpect(status().isCreated()).andExpect(jsonPath("$.total").value(300.0));

        Orcamento orcamento = orcamentoCriado();
        assertEquals(7, orcamento.getValidadeDias());
        assertEquals("PIX", orcamento.getFormaPagamento());
        assertEquals(1, orcamento.getParcelas());
    }

    @Test
    void criarCalculaDescontoEJuros() throws Exception {
        criar("\"desconto\":50,\"formaPagamento\":\"BOLETO\",\"parcelas\":2,\"taxaJuros\":1.5,")
                .andExpect(status().isCreated()).andExpect(jsonPath("$.total").value(257.5));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "\"desconto\":300.01, | desconto",
            "\"desconto\":-1, | desconto",
            "\"validadeDias\":0, | validade",
            "\"formaPagamento\":\"CHEQUE\", | Forma de pagamento",
            "\"formaPagamento\":\"BOLETO\",\"parcelas\":13, | parcelas",
            "\"formaPagamento\":\"BOLETO\",\"parcelas\":0, | parcelas",
            "\"formaPagamento\":\"PIX\",\"parcelas\":2, | parcelados",
            "\"formaPagamento\":\"BOLETO\",\"parcelas\":2,\"taxaJuros\":-1, | juros"})
    void criarRecusaCondicaoInvalida(String campos, String mensagem) throws Exception {
        criar(campos).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString(mensagem)));
        verify(orcamentoRepository, never()).inserirOrcamento(any());
    }

    private ResultActions editarSemCondicoes(int clienteId) throws Exception {
        return mvc.perform(put("/orcamentos/5").header(AUTHORIZATION, token("VENDEDOR"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"clienteId\":" + clienteId + ",\"clienteNome\":\"Maria\",\"usuarioId\":1,\"total\":200,"
                        + "\"itens\":[{\"produtoId\":1,\"quantidade\":2,\"precoUnitario\":100}]}"));
    }

    private Orcamento orcamentoEditado() {
        ArgumentCaptor<Orcamento> orcamento = ArgumentCaptor.forClass(Orcamento.class);
        verify(orcamentoRepository).atualizarOrcamento(orcamento.capture());
        return orcamento.getValue();
    }

    @Test
    void editarSemCondicoesMantemAsGravadas() throws Exception {
        Orcamento orcamento = gravado(1, 100);
        orcamento.setDesconto(dec("20.0"));
        orcamento.setValidadeDias(30);

        editarSemCondicoes(2).andExpect(status().isOk()).andExpect(jsonPath("$.total").value(180.0));

        assertEquals(30, orcamentoEditado().getValidadeDias());
        assertEquals("52998224725", orcamentoEditado().getCpfCnpj());
    }

    @Test
    void trocarOClienteNaoMantemODocumentoDoAnterior() throws Exception {
        gravado(1, 100);

        editarSemCondicoes(3).andExpect(status().isOk());

        assertEquals("N/A", orcamentoEditado().getCpfCnpj());
    }

    @Test
    void orcamentoConvertidoNaoPodeSerEditado() throws Exception {
        gravado(1, 100).setStatus("convertido");

        editarSemCondicoes(2).andExpect(status().isBadRequest());
        verify(orcamentoRepository, never()).atualizarOrcamento(any());
    }

    @Test
    void vendaComumContinuaComOPrecoCadastrado() throws Exception {
        mvc.perform(post("/vendas").header(AUTHORIZATION, token("VENDEDOR"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"funcionarioId\":1,\"formaPagamento\":\"PIX\",\"desconto\":10,"
                                + "\"itens\":[{\"produtoId\":1,\"quantidade\":2,\"precoUnitario\":1}]}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.total").value(290.0));
    }
}
