package com.storebase.controller;

import static com.storebase.Valores.dec;
import com.storebase.ApiTestBase;
import com.storebase.model.Funcionario;
import com.storebase.model.ItemVenda;
import com.storebase.model.Produto;
import com.storebase.model.Venda;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

import java.time.LocalDate;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** US43: classes A, B e C pelo faturamento do periodo. */
class CurvaAbcTest extends ApiTestBase {

    private static ItemVenda item(int produtoId, double preco, int quantidade) {
        Produto produto = new Produto("Produto " + produtoId, "C-" + produtoId, dec(preco), dec("0"), "Informática", java.math.BigDecimal.valueOf(5));
        produto.setId(produtoId);
        return new ItemVenda(produto, java.math.BigDecimal.valueOf(quantidade));
    }

    private static Venda venda(double desconto, ItemVenda... itens) {
        Funcionario vendedor = new Funcionario();
        vendedor.setId(1);
        Venda venda = new Venda(null, vendedor);
        venda.setData(LocalDate.of(2026, 12, 20));
        venda.setDesconto(dec(desconto));
        venda.getItens().addAll(List.of(itens));
        return venda;
    }

    private ResultActions curva(Venda... vendas) throws Exception {
        when(relatorioRepository.listarVendasPorPeriodo(any(), any())).thenReturn(List.of(vendas));
        return mvc.perform(get("/relatorios/curva-abc?dataInicio=2026-12-01&dataFim=2026-12-31")
                .header(AUTHORIZATION, token("ADMINISTRADOR"))).andExpect(status().isOk());
    }

    @Test
    void classificaPeloAcumulado() throws Exception {
        // Total 1000: 500 (50%), 300 (80%), 150 (95%) e 50 (100%). Quem fecha o corte fica na classe.
        curva(venda(0, item(4, 50, 1), item(2, 150, 1), item(1, 500, 1)), venda(0, item(3, 150, 1), item(2, 150, 1)))
                .andExpect(jsonPath("$.total").value(1000.0))
                .andExpect(jsonPath("$.produtos[0].id").value(1))
                .andExpect(jsonPath("$.produtos[0].classe").value("A"))
                .andExpect(jsonPath("$.produtos[1].quantidade").value(2))
                .andExpect(jsonPath("$.produtos[1].participacao").value(30.0))
                .andExpect(jsonPath("$.produtos[1].acumulado").value(80.0))
                .andExpect(jsonPath("$.produtos[1].classe").value("A"))
                .andExpect(jsonPath("$.produtos[2].acumulado").value(95.0))
                .andExpect(jsonPath("$.produtos[2].classe").value("B"))
                .andExpect(jsonPath("$.produtos[3].acumulado").value(100.0))
                .andExpect(jsonPath("$.produtos[3].classe").value("C"))
                .andExpect(jsonPath("$.classes[0].quantidadeProdutos").value(2))
                .andExpect(jsonPath("$.classes[0].total").value(800.0))
                .andExpect(jsonPath("$.classes[0].participacao").value(80.0))
                .andExpect(jsonPath("$.classes[2].classe").value("C"));
    }

    @Test
    void oQueMaisFaturouEhSempreA() throws Exception {
        curva(venda(0, item(1, 900, 1), item(2, 100, 1)))
                .andExpect(jsonPath("$.produtos[0].classe").value("A"))
                .andExpect(jsonPath("$.produtos[1].classe").value("B"))
                .andExpect(jsonPath("$.classes[2].quantidadeProdutos").value(0));
    }

    @Test
    void descontaODescontoEADevolucao() throws Exception {
        ItemVenda devolvido = item(3, 700, 1);
        devolvido.setQuantidadeDevolvida(java.math.BigDecimal.valueOf(1));
        ItemVenda metade = item(1, 100, 2);
        metade.setQuantidadeDevolvida(java.math.BigDecimal.valueOf(1));
        // O desconto de 10% e dividido pelos itens
        curva(venda(20, metade), venda(0, item(2, 60, 1), devolvido))
                .andExpect(jsonPath("$.total").value(150.0))
                .andExpect(jsonPath("$.produtos.length()").value(2))
                .andExpect(jsonPath("$.produtos[0].total").value(90.0))
                .andExpect(jsonPath("$.produtos[1].acumulado").value(100.0));
    }

    @Test
    void periodoSemVendaDevolveListaVazia() throws Exception {
        curva().andExpect(jsonPath("$.total").value(0.0))
                .andExpect(jsonPath("$.produtos").isEmpty())
                .andExpect(jsonPath("$.classes.length()").value(3))
                .andExpect(jsonPath("$.classes[0].participacao").value(0.0));
    }

    @Test
    void soOAdministradorVe() throws Exception {
        for (String cargo : List.of("VENDEDOR", "GERENTE_ESTOQUE")) {
            mvc.perform(get("/relatorios/curva-abc?dataInicio=2026-12-01&dataFim=2026-12-31")
                    .header(AUTHORIZATION, token(cargo))).andExpect(status().isForbidden());
        }
    }
}
