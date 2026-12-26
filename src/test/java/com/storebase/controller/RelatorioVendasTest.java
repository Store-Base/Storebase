package com.storebase.controller;

import static com.storebase.Valores.dec;
import com.storebase.ApiTestBase;
import com.storebase.model.Cliente;
import com.storebase.model.Funcionario;
import com.storebase.model.ItemVenda;
import com.storebase.model.Produto;
import com.storebase.model.Venda;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Totais e divisoes do relatorio de vendas. */
class RelatorioVendasTest extends ApiTestBase {

    private static final Produto MOUSE = produto(1, "Mouse", 100);
    private static final Produto MONITOR = produto(2, "Monitor", 900);

    private static Produto produto(int id, String nome, double preco) {
        Produto produto = new Produto(nome, "C-" + id, dec(preco), dec("0"), "Informática", java.math.BigDecimal.valueOf(5));
        produto.setId(id);
        return produto;
    }

    private static Venda venda(int id, int dia, Integer clienteId, String forma, double desconto, double total,
                               ItemVenda... itens) {
        Funcionario vendedor = new Funcionario();
        vendedor.setId(1);
        vendedor.setNome("Vinicius");
        Cliente cliente = null;
        if (clienteId != null) {
            cliente = new Cliente();
            cliente.setId(clienteId);
            cliente.setNome("Cliente " + clienteId);
            cliente.setCpf("0000000000" + clienteId);
        }
        Venda venda = new Venda(cliente, vendedor);
        venda.setId(id);
        venda.setData(LocalDate.of(2026, 12, dia));
        venda.setFormaPagamento(forma);
        venda.setDesconto(dec(desconto));
        venda.setValorTotal(dec(total));
        venda.getItens().addAll(List.of(itens));
        return venda;
    }

    private static ItemVenda comDesconto(Produto produto, int quantidade, double desconto) {
        ItemVenda item = new ItemVenda(produto, java.math.BigDecimal.valueOf(quantidade));
        item.setDescontoUnitario(dec(desconto));
        return item;
    }

    private static Venda parcelada(Venda venda, int parcelas, double taxaJuros) {
        venda.setParcelas(parcelas);
        venda.setTaxaJuros(dec(taxaJuros));
        return venda;
    }

    @Test
    void somaEDivideAsVendasDoPeriodo() throws Exception {
        when(relatorioRepository.listarVendasPorPeriodo(any(), any())).thenReturn(List.of(
                // R$ 50 no total: 5 no mouse, 45 no monitor
                venda(3, 20, 7, "PIX", 50, 950, new ItemVenda(MOUSE, java.math.BigDecimal.valueOf(1)), new ItemVenda(MONITOR, java.math.BigDecimal.valueOf(1))),
                // R$ 10 em cada mouse e R$ 18 de juros
                parcelada(venda(2, 20, null, "BOLETO", 20, 198, comDesconto(MOUSE, 2, 10)), 2, 5),
                venda(1, 2, 7, null, 0, 100, new ItemVenda(MOUSE, java.math.BigDecimal.valueOf(1)))));

        mvc.perform(get("/relatorios/vendas?dataInicio=2026-12-01&dataFim=2026-12-31")
                        .header(AUTHORIZATION, token("ADMINISTRADOR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quantidadeTotal").value(3))
                .andExpect(jsonPath("$.totalGeral").value(1248.0))
                .andExpect(jsonPath("$.subtotal").value(1300.0))
                .andExpect(jsonPath("$.desconto").value(70.0))
                .andExpect(jsonPath("$.juros").value(18.0))
                .andExpect(jsonPath("$.diferenca").value(0.0))
                .andExpect(jsonPath("$.ticketMedio").value(416.0))
                .andExpect(jsonPath("$.itensVendidos").value(5))
                .andExpect(jsonPath("$.clientesAtendidos").value(1))
                .andExpect(jsonPath("$.porPagamento.OUTROS").value(100.0))
                .andExpect(jsonPath("$.pagamentos[0].nome").value("PIX"))
                .andExpect(jsonPath("$.pagamentos[2].nome").value("Não informado"))
                .andExpect(jsonPath("$.vendedores[0].total").value(1248.0))
                .andExpect(jsonPath("$.porDia[0].data").value("2026-12-02"))
                .andExpect(jsonPath("$.porDia[1].quantidade").value(2))
                .andExpect(jsonPath("$.clientes.length()").value(1))
                .andExpect(jsonPath("$.clientes[0].total").value(1050.0))
                .andExpect(jsonPath("$.clientes[0].ultimaCompra").value("2026-12-20"))
                .andExpect(jsonPath("$.produtos[0].nome").value("Monitor"))
                .andExpect(jsonPath("$.produtos[0].total").value(855.0))
                .andExpect(jsonPath("$.produtos[1].quantidade").value(4))
                .andExpect(jsonPath("$.produtos[1].total").value(375.0))
                .andExpect(jsonPath("$.vendas[1].cliente").isEmpty())
                .andExpect(jsonPath("$.vendas[1].juros").value(18.0))
                .andExpect(jsonPath("$.vendas[1].itens[0].total").value(180.0));
    }

    /** Vendas gravadas por versoes antigas podem ter um total que nao bate com os itens. */
    @Test
    void totalQueNaoBateComOsItensNaoViraJuros() throws Exception {
        when(relatorioRepository.listarVendasPorPeriodo(any(), any())).thenReturn(List.of(
                // o desconto foi gravado, mas nao saiu do total
                venda(4, 20, 7, "PIX", 30, 100, new ItemVenda(MOUSE, java.math.BigDecimal.valueOf(1))),
                parcelada(venda(3, 20, 7, "BOLETO", 0, 110, new ItemVenda(MOUSE, java.math.BigDecimal.valueOf(1))), 2, 5),
                // parcelada, com o total abaixo dos itens
                parcelada(venda(2, 20, 7, "BOLETO", 0, 90, new ItemVenda(MOUSE, java.math.BigDecimal.valueOf(1))), 2, 5),
                venda(1, 2, 7, null, 0, 700, new ItemVenda(MONITOR, java.math.BigDecimal.valueOf(1)))));

        mvc.perform(get("/relatorios/vendas?dataInicio=2026-12-01&dataFim=2026-12-31")
                        .header(AUTHORIZATION, token("ADMINISTRADOR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalGeral").value(1000.0))
                .andExpect(jsonPath("$.juros").value(10.0))
                .andExpect(jsonPath("$.diferenca").value(-180.0))
                .andExpect(jsonPath("$.vendas[0].juros").value(0.0))
                .andExpect(jsonPath("$.vendas[0].diferenca").value(30.0))
                .andExpect(jsonPath("$.vendas[1].juros").value(10.0))
                .andExpect(jsonPath("$.vendas[1].diferenca").value(0.0))
                .andExpect(jsonPath("$.vendas[2].juros").value(0.0))
                .andExpect(jsonPath("$.vendas[2].diferenca").value(-10.0))
                .andExpect(jsonPath("$.vendas[3].juros").value(0.0))
                .andExpect(jsonPath("$.vendas[3].diferenca").value(-200.0));
    }

    @Test
    void periodoSemVendasSaiZerado() throws Exception {
        mvc.perform(get("/relatorios/vendas?dataInicio=2026-12-01&dataFim=2026-12-31")
                        .header(AUTHORIZATION, token("ADMINISTRADOR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ticketMedio").value(0.0))
                .andExpect(jsonPath("$.vendas").isEmpty());
    }
}
