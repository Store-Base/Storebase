package com.storebase.controller;

import static com.storebase.Valores.dec;
import com.storebase.ApiTestBase;
import com.storebase.model.Cliente;
import com.storebase.model.Emitente;
import com.storebase.model.ItemOrcamento;
import com.storebase.model.Orcamento;
import com.storebase.model.PainelTributos;
import com.storebase.model.Produto;
import com.storebase.model.RegraTributaria;
import com.storebase.model.SimulacaoTributos;
import com.storebase.model.Venda;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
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

/** CT60, CT61 e CT63 sem banco: tributos gravados na venda e painel fiscal. Valores ficticios (D20). */
class TributosVendaTest extends ApiTestBase {

    @BeforeEach
    void cenario() {
        when(configuracaoTributariaRepository.reformaAtiva()).thenReturn(true);
        when(emitenteRepository.buscar()).thenReturn(Optional.of(
                new Emitente("Loja Teste", "11222333000181", "PR", "4113700", 3, "REGULAR", null)));
        when(configuracaoTributariaRepository.inicioCobranca()).thenReturn(Optional.of(LocalDate.now().plusDays(1)));
        produto(1, 50, "12345678");
        produto(2, 100, null);
        when(produtoRepository.movimentarEstoque(anyInt(), any(), any())).thenReturn(1);
        Cliente cliente = new Cliente();
        cliente.setId(5);
        cliente.setUf("SP");
        cliente.setCodigoIbge("3550308");
        when(clienteRepository.buscarPorId(5)).thenReturn(Optional.of(cliente));
        when(matrizTributariaRepository.buscarVigente(eq("12345678"), eq("PR"), any(), any()))
                .thenReturn(Optional.of(regra("5")));
        when(matrizTributariaRepository.buscarVigente(eq("12345678"), eq("SP"), any(), any()))
                .thenReturn(Optional.of(regra("7")));
        when(vendaRepository.inserirPedido(any())).thenReturn(9);
    }

    @Test
    void vendaGravaOsTributosSoDoItemComRegraEComODescontoRateado() throws Exception {
        // Itens de 100 e 100, desconto de 20: 90 para cada.
        vender("\"desconto\":20,", "{\"produtoId\":1,\"quantidade\":2},{\"produtoId\":2,\"quantidade\":1}")
                .andExpect(status().isCreated())
                // Antes da data de cobranca, o total nao muda com os tributos.
                .andExpect(jsonPath("$.total").value(180.0));

        SimulacaoTributos.Item gravado = gravado();
        assertEquals(1, gravado.produtoId());
        assertEquals("999001", gravado.cClassTrib());
        assertEquals(new BigDecimal("90.00"), gravado.tributos().baseCalculo());
        assertEquals(new BigDecimal("4.50"), gravado.tributos().valorCbs());
    }

    @Test
    void entregaUsaODestinoDoCliente() throws Exception {
        vender("\"clienteId\":5,\"entrega\":true,", "{\"produtoId\":1,\"quantidade\":2}")
                .andExpect(status().isCreated());

        assertEquals(new BigDecimal("7.00"), gravado().tributos().valorCbs());
    }

    @Test
    void reformaDesligadaVendeSemGravarTributo() throws Exception {
        when(configuracaoTributariaRepository.reformaAtiva()).thenReturn(false);

        vender("", "{\"produtoId\":1,\"quantidade\":2}").andExpect(status().isCreated());

        verify(tributoVendaRepository, never()).inserir(anyInt(), any());
    }

    @Test
    void orcamentoConvertidoGravaComOPrecoCombinadoEODestinoEscolhido() throws Exception {
        Produto produto = new Produto();
        produto.setId(1);
        Orcamento orcamento = new Orcamento(5, 1, "Maria", "52998224725");
        orcamento.setId(3);
        orcamento.setData(LocalDate.now().toString());
        orcamento.setValidadeDias(7);
        orcamento.setDesconto(dec("0.0"));
        orcamento.setFormaPagamento("PIX");
        orcamento.setParcelas(1);
        orcamento.setTaxaJuros(dec("0.0"));
        orcamento.setItens(new ArrayList<>(List.of(new ItemOrcamento(3, produto, BigDecimal.valueOf(1), dec("200")))));
        when(orcamentoRepository.buscarPorId(3)).thenReturn(Optional.of(orcamento));

        mvc.perform(post("/orcamentos/3/converter?entrega=true").header(AUTHORIZATION, token("VENDEDOR")))
                .andExpect(status().isCreated());

        assertEquals(new BigDecimal("14.00"), gravado().tributos().valorCbs());
    }

    @Test
    void consultaDevolveOsGravadosSemOlharAMatriz() throws Exception {
        vender("", "{\"produtoId\":1,\"quantidade\":2}").andExpect(status().isCreated());
        SimulacaoTributos.Item gravado = gravado();
        when(vendaRepository.buscarPorId(9)).thenReturn(Optional.of(new Venda()));
        when(tributoVendaRepository.listarPorVenda(9)).thenReturn(List.of(gravado));
        when(matrizTributariaRepository.buscarVigente(any(), any(), any(), any()))
                .thenReturn(Optional.of(regra("50")));

        tributos(9).andExpect(status().isOk())
                .andExpect(jsonPath("$.itens[0].cClassTrib").value("999001"))
                .andExpect(jsonPath("$.totais.valorCbs").value(5.0))
                .andExpect(jsonPath("$.totais.totalReforma").value(8.0));
    }

    @Test
    void vendaSemTributoDevolveListaVaziaEVendaInexistenteErro() throws Exception {
        when(vendaRepository.buscarPorId(9)).thenReturn(Optional.of(new Venda()));

        tributos(9).andExpect(status().isOk())
                .andExpect(jsonPath("$.itens", hasSize(0)))
                .andExpect(jsonPath("$.totais", nullValue()));
        tributos(10).andExpect(status().isBadRequest());
    }

    @Test
    void painelESoDoAdministradorEConfereOPeriodo() throws Exception {
        BigDecimal um = BigDecimal.ONE;
        when(tributoVendaRepository.somarPeriodo(LocalDate.of(2027, 1, 1), LocalDate.of(2027, 1, 31)))
                .thenReturn(new PainelTributos(BigDecimal.TEN, um, um, um, um, um, um, um, um, um, um, um));

        painel("ADMINISTRADOR", "2027-01-01", "2027-01-31").andExpect(status().isOk())
                .andExpect(jsonPath("$.receitaLiquida").value(10));
        painel("ADMINISTRADOR", "2027-02-01", "2027-01-31").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("inicio")));
        painel("VENDEDOR", "2027-01-01", "2027-01-31").andExpect(status().isForbidden());
    }

    private SimulacaoTributos.Item gravado() {
        ArgumentCaptor<SimulacaoTributos.Item> item = ArgumentCaptor.forClass(SimulacaoTributos.Item.class);
        verify(tributoVendaRepository).inserir(eq(9), item.capture());
        return item.getValue();
    }

    private ResultActions vender(String campos, String itens) throws Exception {
        return mvc.perform(post("/vendas").header(AUTHORIZATION, token("VENDEDOR"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"funcionarioId\":1,\"formaPagamento\":\"PIX\"," + campos + "\"itens\":[" + itens + "]}"));
    }

    private ResultActions tributos(int id) throws Exception {
        return mvc.perform(get("/vendas/" + id + "/tributos").header(AUTHORIZATION, token("VENDEDOR")));
    }

    private ResultActions painel(String perfil, String inicio, String fim) throws Exception {
        return mvc.perform(get("/dashboard/tributos").param("dataInicio", inicio).param("dataFim", fim)
                .header(AUTHORIZATION, token(perfil)));
    }

    private void produto(int id, double preco, String ncm) {
        Produto produto = new Produto("Produto " + id, "REF-" + id, dec(preco), dec("1"), "Teste", BigDecimal.valueOf(10));
        produto.setId(id);
        produto.setNcm(ncm);
        when(produtoRepository.buscarPorId(id)).thenReturn(Optional.of(produto));
    }

    private static RegraTributaria regra(String aliqCbs) {
        BigDecimal zero = BigDecimal.ZERO;
        return new RegraTributaria(1L, "12345678", "PR", null, LocalDate.of(2020, 1, 1), null, "999", "999001",
                new BigDecimal(aliqCbs), new BigDecimal("2"), BigDecimal.ONE, zero, zero, zero,
                "00", BigDecimal.TEN, null, zero, zero, zero, zero);
    }
}
