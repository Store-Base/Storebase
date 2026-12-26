package com.storebase.controller;

import static com.storebase.Valores.dec;
import com.storebase.ApiTestBase;
import com.storebase.model.FormaPagamento;
import com.storebase.model.ItemOrcamento;
import com.storebase.model.ItemVenda;
import com.storebase.model.Orcamento;
import com.storebase.model.Produto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Desconto por item e limite da categoria na venda, no orcamento e na conversao. */
class DescontoVendaTest extends ApiTestBase {

    /** Mouse de R$ 100, categoria com limite de 10%. */
    @BeforeEach
    void mouseComLimite() {
        when(produtoRepository.buscarPorId(1)).thenReturn(Optional.of(mouse()));
        when(produtoRepository.movimentarEstoque(anyInt(), any(), any())).thenReturn(1);
        when(categoriaRepository.buscarLimites()).thenReturn(Map.of("Periféricos", new BigDecimal("10")));
    }

    private static Produto mouse() {
        Produto produto = new Produto("Mouse", "MS-001", dec("100"), dec("55"), "Periféricos", BigDecimal.valueOf(50));
        produto.setId(1);
        return produto;
    }

    private void porItem() {
        when(configuracaoVendaRepository.descontoPorItem()).thenReturn(true);
    }

    private ResultActions enviar(String rota, String campos, String item) throws Exception {
        return mvc.perform(post(rota).header(AUTHORIZATION, token("VENDEDOR"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"clienteId\":2,\"formaPagamento\":\"PIX\"," + campos
                        + "\"itens\":[{\"produtoId\":1,\"quantidade\":3,\"precoUnitario\":100" + item + "}]}"));
    }

    /** Orcamento 5: 3 mouses com R$ 10 de desconto em cada um. */
    private Orcamento gravado() {
        ItemOrcamento item = new ItemOrcamento(5, mouse(), BigDecimal.valueOf(3), dec("100"));
        item.setDescontoUnitario(dec("10"));
        Orcamento orcamento = new Orcamento(2, 1, "Maria", "N/A");
        orcamento.setId(5);
        orcamento.setData(LocalDate.now().toString());
        orcamento.setValidadeDias(7);
        orcamento.setDesconto(dec("30.0"));
        orcamento.setFormaPagamento("CREDIARIO");
        orcamento.setParcelas(6);
        orcamento.setTaxaJuros(dec("0.0"));
        orcamento.setItens(new ArrayList<>(List.of(item)));
        when(orcamentoRepository.buscarPorId(5)).thenReturn(Optional.of(orcamento));
        return orcamento;
    }

    @Test
    void vendaComDescontoPorItemGravaOTotalEODeCadaItem() throws Exception {
        porItem();
        enviar("/vendas", "", ",\"descontoUnitario\":10").andExpect(status().isCreated())
                .andExpect(jsonPath("$.total").value(270.0));

        ArgumentCaptor<ItemVenda> item = ArgumentCaptor.forClass(ItemVenda.class);
        verify(vendaRepository).inserirItem(anyInt(), item.capture());
        assertEquals(dec("10"), item.getValue().getDescontoUnitario());
        assertEquals(dec("300"), item.getValue().getSubtotal());
    }

    @Test
    void vendaEOrcamentoRecusamAcimaDoLimite() throws Exception {
        for (String rota : List.of("/vendas", "/orcamentos")) {
            enviar(rota, "\"desconto\":30.01,", "").andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.message", containsString("limite da categoria Periféricos")));
            enviar(rota, "\"desconto\":30,", "").andExpect(status().isCreated());
        }
        porItem();
        for (String rota : List.of("/vendas", "/orcamentos")) {
            enviar(rota, "", ",\"descontoUnitario\":10.01").andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.message", containsString("limite da categoria Periféricos")));
            enviar(rota, "\"desconto\":30,", "").andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.message", containsString("por item")));
        }
    }

    @Test
    void conversaoMantemOCombinadoMesmoComConfiguracaoELimiteNovos() throws Exception {
        gravado();
        when(categoriaRepository.buscarLimites()).thenReturn(Map.of("Periféricos", BigDecimal.ZERO));
        when(formaPagamentoRepository.buscar("CREDIARIO"))
                .thenReturn(Optional.of(new FormaPagamento("CREDIARIO", "Crediário", 3, false)));

        mvc.perform(post("/orcamentos/5/converter").header(AUTHORIZATION, token("VENDEDOR")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.total").value(270.0))
                .andExpect(jsonPath("$.itens[0].descontoUnitario").value(10.0));
    }

    @Test
    void editarMantemAFormaDesativadaMasNaoAceitaTrocarParaUma() throws Exception {
        gravado();
        porItem();
        when(formaPagamentoRepository.buscar("CREDIARIO"))
                .thenReturn(Optional.of(new FormaPagamento("CREDIARIO", "Crediário", 6, false)));
        String itens = "\"itens\":[{\"produtoId\":1,\"quantidade\":1,\"precoUnitario\":100}]}";

        mvc.perform(put("/orcamentos/5").header(AUTHORIZATION, token("VENDEDOR"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"clienteId\":2," + itens))
                .andExpect(status().isOk()).andExpect(jsonPath("$.total").value(100.0));
        mvc.perform(put("/orcamentos/5").header(AUTHORIZATION, token("VENDEDOR"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"clienteId\":2,\"parcelas\":2," + itens))
                .andExpect(status().isBadRequest());
    }

    @Test
    void removerOItemTiraODescontoDele() throws Exception {
        Orcamento orcamento = gravado();
        ItemOrcamento cabo = new ItemOrcamento(5, new Produto("Cabo", "CB-1", dec("20"), dec("5"), null, BigDecimal.valueOf(9)), BigDecimal.valueOf(1), dec("20"));
        cabo.getProduto().setId(2);
        Orcamento depois = new Orcamento(2, 1, "Maria", "N/A");
        depois.setId(5);
        depois.setDesconto(dec("30.0"));
        depois.setParcelas(1);
        depois.setTaxaJuros(dec("0.0"));
        depois.setItens(new ArrayList<>(List.of(cabo)));
        when(orcamentoRepository.buscarPorId(5)).thenReturn(Optional.of(orcamento), Optional.of(depois));

        mvc.perform(delete("/orcamentos/5/itens/1").header(AUTHORIZATION, token("VENDEDOR")))
                .andExpect(status().isNoContent());

        verify(orcamentoRepository).atualizarTotais(5, dec("0"), dec("0"), dec("20"));
    }

    @Test
    void soOAdministradorEscolheOTipoDeDesconto() throws Exception {
        String corpo = "{\"descontoPorItem\":true}";
        mvc.perform(put("/configuracoes/venda").header(AUTHORIZATION, token("VENDEDOR"))
                .contentType(MediaType.APPLICATION_JSON).content(corpo)).andExpect(status().isForbidden());
        verify(configuracaoVendaRepository, never()).salvar(eq(true), anyBoolean());
        mvc.perform(put("/configuracoes/venda").header(AUTHORIZATION, token("ADMINISTRADOR"))
                .contentType(MediaType.APPLICATION_JSON).content(corpo)).andExpect(status().isNoContent());
        verify(configuracaoVendaRepository).salvar(true, false);
        mvc.perform(get("/configuracoes/venda").header(AUTHORIZATION, token("VENDEDOR")))
                .andExpect(jsonPath("$.descontoPorItem").value(false));
        verify(vendaRepository, never()).inserirPedido(any());
    }
}
