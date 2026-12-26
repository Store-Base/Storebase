package com.storebase.controller;

import static com.storebase.Valores.dec;
import com.storebase.ApiTestBase;
import com.storebase.model.Cliente;
import com.storebase.model.Emitente;
import com.storebase.model.ItemVenda;
import com.storebase.model.Orcamento;
import com.storebase.model.Produto;
import com.storebase.model.RegraTributaria;
import com.storebase.model.Venda;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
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

/**
 * Regime, CFOP e CST por item e os impostos que somam ao total. Produto de 100, com CBS 10, IBS 1, IPI 5 e
 * ICMS 18: aliquotas ficticias (D20).
 */
class ImpostosNoTotalTest extends ApiTestBase {

    private final Produto produto = new Produto("Mouse", "REF-1", dec("100"), dec("1"), "Teste", BigDecimal.valueOf(50));
    private final Cliente cliente = new Cliente();

    @BeforeEach
    void cenario() {
        when(configuracaoTributariaRepository.reformaAtiva()).thenReturn(true);
        cobranca(true);
        loja(3, "REGULAR");
        produto.setId(1);
        produto.setNcm("12345678");
        when(produtoRepository.buscarPorId(1)).thenReturn(Optional.of(produto));
        when(produtoRepository.movimentarEstoque(anyInt(), any(), any())).thenReturn(1);
        cliente.setId(5);
        cliente.setCpf("11222333000181");
        cliente.setUf("PR");
        cliente.setCodigoIbge("4113700");
        cliente.setIndicadorIe(1);
        when(clienteRepository.buscarPorId(5)).thenReturn(Optional.of(cliente));
        when(matrizTributariaRepository.buscarVigente(any(), any(), any(), any())).thenReturn(Optional.of(regra()));
        when(vendaRepository.inserirPedido(any())).thenReturn(9);
    }

    @ParameterizedTest(name = "CRT {0}, {1}, cobranca iniciada {2}: total de {3}")
    @CsvSource({
            "3, REGULAR, true,  116",  // CBS, IBS e IPI
            "3, REGULAR, false, 105",  // so o IPI
            "1, REGULAR, true,  111",  // optou pelo regime regular; o IPI fica na guia do Simples
            "1, SIMPLES, true,  100",
            "2, SIMPLES, true,  101",  // acima do sublimite, so o IBS sai da guia
            "2, REGULAR, true,  111",
            "4, SIMPLES, true,  100"})
    void cadaRegimeSomaOsSeus(int crt, String regime, boolean iniciada, double total) throws Exception {
        loja(crt, regime);
        cobranca(iniciada);

        vender("", "").andExpect(status().isCreated())
                .andExpect(jsonPath("$.total").value(total))
                .andExpect(jsonPath("$.impostosSomados").value(total - 100));
    }

    @Test
    void impostosEntramAntesDosJurosENoItemGravado() throws Exception {
        vender("\"desconto\":10,\"formaPagamento\":\"CARTAO_CREDITO\",\"parcelas\":2,\"taxaJuros\":1,", "")
                .andExpect(status().isCreated())
                // 90 de produto + 14,40 de impostos = 104,40, e mais 2% de juros.
                .andExpect(jsonPath("$.total").value(106.49));

        assertEquals(dec("14.40"), gravado().getImpostosSomados());
    }

    @Test
    void totalDiferenteDoMostradoNaTelaERecusado() throws Exception {
        vender("\"impostosSomados\":16,", "").andExpect(status().isCreated());
        vender("\"impostosSomados\":5,", "").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("16,00")));
    }

    @Test
    void calculoDesligadoNaoSomaMasGravaCfopECst() throws Exception {
        when(configuracaoTributariaRepository.reformaAtiva()).thenReturn(false);

        vender("", "").andExpect(status().isCreated()).andExpect(jsonPath("$.total").value(100.0));

        assertEquals("5102", gravado().getCfop());
        assertEquals("00", gravado().getCst());
    }

    @Test
    void semOsDadosDaLojaVendeSemCodigos() throws Exception {
        when(emitenteRepository.buscar()).thenReturn(Optional.empty());

        vender("", ",\"cfop\":\"5102\",\"cst\":\"60\"").andExpect(status().isCreated())
                .andExpect(jsonPath("$.total").value(100.0));

        assertNull(gravado().getCfop());
    }

    @ParameterizedTest(name = "CRT {0}, contribuinte {1}: CFOP {2} com {3} -> {4}")
    @CsvSource(delimiter = '|', value = {
            "3 | 9 | 5102 | 00  |",
            "3 | 9 | 5102 | 60  | não combina com o CFOP 5102",
            "3 | 9 | 5405 | 60  |",
            "3 | 9 | 5405 | 00  | não combina com o CFOP 5405",
            "3 | 1 | 5403 | 10  |",
            "3 | 1 | 5403 | 00  | não combina",
            "3 | 9 | 5403 | 10  | só serve para cliente contribuinte",
            "3 | 1 | 5102 | 51  |",
            "3 | 9 | 5102 | 51  | não combina",
            "3 | 9 | 5102 | 102 | não é um CST válido",
            "1 | 9 | 5102 | 102 |",
            "1 | 9 | 5102 | 00  | não é um CSOSN válido",
            "1 | 9 | 5405 | 500 |",
            "1 | 9 | 5102 | 101 | não combina",
            "1 | 1 | 5102 | 101 |",
            "4 | 9 | 5102 | 102 |",
            "4 | 9 | 5405 | 500 | o MEI não usa",
            "4 | 9 | 5102 | 103 | não combina",
            "3 | 9 | 6102 | 00  | dentro do estado",
            "3 | 9 | 1102 | 00  | não é um CFOP de venda"})
    void cstQueNaoCombinaComOCfopBloqueiaAVenda(int crt, int indicador, String cfop, String cst, String erro)
            throws Exception {
        loja(crt, crt == 3 ? "REGULAR" : "SIMPLES");
        cliente.setIndicadorIe(indicador);

        ResultActions venda = vender("\"clienteId\":5,",
                ",\"cfop\":\"" + cfop + "\",\"cst\":\"" + cst + "\"");

        if (erro == null) {
            venda.andExpect(status().isCreated());
            assertEquals(cfop, gravado().getCfop());
            assertEquals(cst, gravado().getCst());
        } else {
            venda.andExpect(status().isBadRequest()).andExpect(jsonPath("$.message", containsString(erro)));
            verify(vendaRepository, never()).inserirPedido(any());
        }
        // O cadastro do produto nao muda.
        verify(produtoRepository, never()).atualizar(any());
    }

    /** O codigo do produto vale mesmo com ponto, com a origem na frente ou do outro regime. */
    @ParameterizedTest(name = "CRT {0}, produto {1}/{2}, UF {3}: {4}/{5}")
    @CsvSource(delimiter = '|', value = {
            "3 |       |     | PR | 5102 | 00",
            "1 |       |     | PR | 5102 | 102",
            "3 | 5.101 | 000 | PR | 5101 | 00",
            "3 | 5405  | 060 | PR | 5405 | 60",
            "1 | 5405  | 060 | PR | 5405 | 500",
            "3 | 5405  | 500 | PR | 5405 | 60",
            "3 |       | 60  | PR | 5405 | 60",
            "1 | 5405  |     | PR | 5405 | 500",
            "4 | 5405  | 500 | PR | 5102 | 102",
            "3 |       |     | SP | 6102 | 00",
            "3 | 5405  | 60  | SP | 6404 | 60",
            "3 | xyz   | zz  | PR | 5102 | 00"})
    void sugereOsCodigosDoProdutoNoRegimeEDestino(int crt, String cfop, String cst, String uf, String cfopEsperado,
                                                  String cstEsperado) throws Exception {
        loja(crt, crt == 3 ? "REGULAR" : "SIMPLES");
        produto.setCfop(cfop);
        produto.setCst(cst);
        cliente.setUf(uf);

        conferir("{\"clienteId\":5,\"entrega\":true,\"itens\":[{\"produtoId\":1,\"quantidade\":1}]}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.itens[0].cfop").value(cfopEsperado))
                .andExpect(jsonPath("$.itens[0].cst").value(cstEsperado))
                .andExpect(jsonPath("$.itens[0].erro").doesNotExist());
    }

    @Test
    void outroEstadoUsaCfopProprioDeNaoContribuinte() throws Exception {
        cliente.setUf("SP");
        cliente.setIndicadorIe(9);

        conferir("{\"clienteId\":5,\"entrega\":true,\"itens\":[{\"produtoId\":1,\"quantidade\":1}]}")
                .andExpect(jsonPath("$.interestadual").value(true))
                .andExpect(jsonPath("$.itens[0].cfop").value("6108"))
                .andExpect(jsonPath("$.cfops[*].codigo", hasItem("6102")))
                .andExpect(jsonPath("$.cfops[*].codigo", not(hasItem("5102"))));
    }

    @Test
    void cadastroDoProdutoComCodigosQueNaoCombinamBloqueia() throws Exception {
        produto.setCfop("5102");
        produto.setCst("60");

        vender("", "").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("Mouse")));
        vender("", ",\"cst\":\"00\"").andExpect(status().isCreated());
    }

    @Test
    void listaParaOProdutoSegueORegimeEValeParaOEstoque() throws Exception {
        loja(4, "SIMPLES");
        mvc.perform(get("/tributos/codigos").header(AUTHORIZATION, token("GERENTE_ESTOQUE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.usaCsosn").value(true))
                .andExpect(jsonPath("$.cfops[0].codigo").value("5102"))
                .andExpect(jsonPath("$.cfops[0].csts", hasSize(4)));

        when(emitenteRepository.buscar()).thenReturn(Optional.empty());
        mvc.perform(get("/tributos/codigos").header(AUTHORIZATION, token("VENDEDOR")))
                .andExpect(jsonPath("$.disponivel").value(false));
    }

    @Test
    void orcamentoGuardaAEstimativaDosImpostos() throws Exception {
        mvc.perform(post("/orcamentos").header(AUTHORIZATION, token("VENDEDOR")).contentType(MediaType.APPLICATION_JSON)
                .content("{\"clienteId\":5,\"itens\":[{\"produtoId\":1,\"quantidade\":2,\"precoUnitario\":100}]}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.total").value(232.0));

        ArgumentCaptor<Orcamento> orcamento = ArgumentCaptor.forClass(Orcamento.class);
        verify(orcamentoRepository).inserirOrcamento(orcamento.capture());
        assertEquals(dec("32"), orcamento.getValue().getImpostosSomados());
    }

    @Test
    void devolucaoIncluiOsImpostosDoItem() throws Exception {
        Venda venda = new Venda();
        venda.setId(9);
        Produto outro = new Produto("Cabo", "REF-2", dec("100"), dec("1"), "Teste", BigDecimal.valueOf(50));
        outro.setId(2);
        ItemVenda comImposto = new ItemVenda(produto, BigDecimal.valueOf(1));
        comImposto.setImpostosSomados(dec("16"));
        venda.getItens().add(comImposto);
        venda.getItens().add(new ItemVenda(outro, BigDecimal.valueOf(1)));
        venda.setImpostosSomados(dec("16"));
        venda.setValorTotal(dec("216"));
        when(vendaRepository.buscarPorId(9)).thenReturn(Optional.of(venda));

        mvc.perform(get("/devolucoes/venda/9").header(AUTHORIZATION, token("VENDEDOR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.itens[0].valorPago").value(116.0))
                .andExpect(jsonPath("$.itens[1].valorPago").value(100.0));
    }

    private ItemVenda gravado() {
        ArgumentCaptor<ItemVenda> item = ArgumentCaptor.forClass(ItemVenda.class);
        verify(vendaRepository).inserirItem(anyInt(), item.capture());
        return item.getValue();
    }

    private ResultActions vender(String campos, String camposDoItem) throws Exception {
        String pagamento = campos.contains("formaPagamento") ? "" : "\"formaPagamento\":\"PIX\",";
        return mvc.perform(post("/vendas").header(AUTHORIZATION, token("VENDEDOR"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"funcionarioId\":1," + pagamento + campos
                        + "\"itens\":[{\"produtoId\":1,\"quantidade\":1" + camposDoItem + "}]}"));
    }

    private ResultActions conferir(String corpo) throws Exception {
        return mvc.perform(post("/tributos/codigos").header(AUTHORIZATION, token("VENDEDOR"))
                .contentType(MediaType.APPLICATION_JSON).content(corpo));
    }

    private void loja(int crt, String regime) {
        when(emitenteRepository.buscar()).thenReturn(Optional.of(
                new Emitente("Loja Teste", "11222333000181", "PR", "4113700", crt, regime, null)));
    }

    private void cobranca(boolean iniciada) {
        when(configuracaoTributariaRepository.inicioCobranca())
                .thenReturn(Optional.of(LocalDate.now().plusDays(iniciada ? 0 : 1)));
    }

    private static RegraTributaria regra() {
        BigDecimal zero = BigDecimal.ZERO;
        return new RegraTributaria(1L, "12345678", "PR", null, LocalDate.of(2020, 1, 1), null, "999", "999001",
                BigDecimal.TEN, new BigDecimal("0.6"), new BigDecimal("0.4"), zero, zero, zero,
                "00", new BigDecimal("18"), "50", new BigDecimal("5"), zero, zero, zero);
    }
}
