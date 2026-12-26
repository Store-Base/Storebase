package com.storebase.controller;

import static com.storebase.Valores.dec;
import com.storebase.ApiTestBase;
import com.storebase.model.Cliente;
import com.storebase.model.Emitente;
import com.storebase.model.Produto;
import com.storebase.model.RegraTributaria;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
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

/** CT58: liga e desliga a Reforma e simula a venda. Codigos e aliquotas ficticios (D20). */
class SimulacaoTributosTest extends ApiTestBase {

    private static final String VENDA = "{\"itens\":[{\"produtoId\":1,\"quantidade\":2}]}";
    private static final String ENTREGA =
            "{\"clienteId\":5,\"entrega\":true,\"itens\":[{\"produtoId\":1,\"quantidade\":2}]}";

    private static final LocalDate FUTURO = LocalDate.now().plusDays(1);

    private final Cliente cliente = new Cliente();

    @BeforeEach
    void cenario() {
        when(configuracaoTributariaRepository.reformaAtiva()).thenReturn(true);
        when(configuracaoTributariaRepository.inicioCobranca()).thenReturn(Optional.of(FUTURO));
        emitente("REGULAR");
        produto(1, "Mouse", 50, "12345678");
        produto(2, "Cabo", 20, null);
        cliente.setId(5);
        cliente.setUf("SP");
        cliente.setCodigoIbge("3550308");
        when(clienteRepository.buscarPorId(5)).thenReturn(Optional.of(cliente));
        when(matrizTributariaRepository.buscarVigente(eq("12345678"), eq("PR"), eq("4113700"), any()))
                .thenReturn(Optional.of(regra("PR", "5")));
        when(matrizTributariaRepository.buscarVigente(eq("12345678"), eq("SP"), eq("3550308"), any()))
                .thenReturn(Optional.of(regra("SP", "7")));
    }

    @Test
    void configuracaoEConsultadaNaVendaEAlteradaSoPeloAdministrador() throws Exception {
        mvc.perform(get("/tributos/configuracao").header(AUTHORIZATION, token("VENDEDOR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reformaAtiva").value(true));

        configurar("VENDEDOR", "{\"reformaAtiva\":false}").andExpect(status().isForbidden());
        configurar("ADMINISTRADOR", "{}").andExpect(status().isBadRequest());
        verify(configuracaoTributariaRepository, never()).salvar(anyBoolean(), any());

        configurar("ADMINISTRADOR", "{\"reformaAtiva\":false}").andExpect(status().isNoContent());
        verify(configuracaoTributariaRepository).salvar(false, FUTURO);
    }

    @Test
    void reformaDesligadaNaoCalculaNada() throws Exception {
        when(configuracaoTributariaRepository.reformaAtiva()).thenReturn(false);

        simular(VENDA).andExpect(status().isOk())
                .andExpect(jsonPath("$.reformaAtiva").value(false))
                .andExpect(jsonPath("$.itens", hasSize(0)))
                .andExpect(jsonPath("$.totais", nullValue()))
                .andExpect(jsonPath("$.avisos", hasSize(0)));
        verifyNoInteractions(matrizTributariaRepository);
    }

    @Test
    void vendaPresencialUsaODestinoDaLojaEDevolveCodigosETotais() throws Exception {
        simular("{\"clienteId\":5,\"desconto\":10,\"itens\":[{\"produtoId\":1,\"quantidade\":2,\"precoUnitario\":55}]}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.itens[0].cstIbsCbs").value("999"))
                .andExpect(jsonPath("$.itens[0].cClassTrib").value("999001"))
                .andExpect(jsonPath("$.itens[0].ncm").value("12345678"))
                .andExpect(jsonPath("$.itens[0].valor").value(100.0))
                .andExpect(jsonPath("$.itens[0].tributos.valorCbs").value(5.0))
                .andExpect(jsonPath("$.totais.valorIbsUf").value(2.0))
                .andExpect(jsonPath("$.totais.valorIbsMun").value(1.0))
                .andExpect(jsonPath("$.totais.valorIcms").value(10.0))
                .andExpect(jsonPath("$.totais.totalReforma").value(8.0))
                // Antes da data de cobranca, nada disso entra no total.
                .andExpect(jsonPath("$.totais.totalComTributos").value(100.0))
                .andExpect(jsonPath("$.totais.somados", hasSize(0)))
                .andExpect(jsonPath("$.inicioCobranca").value(FUTURO.toString()))
                .andExpect(jsonPath("$.avisos", hasSize(0)));
    }

    @Test
    void vendaComEntregaUsaODestinoDoCliente() throws Exception {
        simular(ENTREGA).andExpect(status().isOk())
                .andExpect(jsonPath("$.totais.valorProdutos").value(100.0))
                .andExpect(jsonPath("$.totais.valorCbs").value(7.0));
    }

    @Test
    void itemSemNcmOuSemRegraFicaSemTributoComAviso() throws Exception {
        produto(3, "Fone", 30, "87654321");

        simular("{\"itens\":[{\"produtoId\":1,\"quantidade\":2},{\"produtoId\":2,\"quantidade\":1},"
                + "{\"produtoId\":3,\"quantidade\":1}]}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.itens", hasSize(3)))
                .andExpect(jsonPath("$.itens[1].tributos", nullValue()))
                .andExpect(jsonPath("$.itens[2].cClassTrib", nullValue()))
                .andExpect(jsonPath("$.totais.valorProdutos").value(150.0))
                .andExpect(jsonPath("$.totais.totalReforma").value(8.0))
                .andExpect(jsonPath("$.avisos", hasSize(2)))
                .andExpect(jsonPath("$.avisos[0]", containsString("Cabo")))
                .andExpect(jsonPath("$.avisos[1]", containsString("87654321")));
    }

    @Test
    void semDestinoAVendaInteiraFicaSemTributoComUmAviso() throws Exception {
        String avulsa = "{\"entrega\":true,\"itens\":[{\"produtoId\":1,\"quantidade\":1},{\"produtoId\":2,\"quantidade\":1}]}";
        semTributo(simular(avulsa), "Escolha o cliente");

        cliente.setCodigoIbge(null);
        semTributo(simular(ENTREGA), "código IBGE");

        when(emitenteRepository.buscar()).thenReturn(Optional.empty());
        semTributo(simular(VENDA), "Configurações");
    }

    @Test
    void simplesNacionalEOrgaoPublicoGeramAviso() throws Exception {
        emitente("SIMPLES");
        cliente.setOrgaoPublico(true);

        simular(ENTREGA).andExpect(status().isOk())
                .andExpect(jsonPath("$.totais.valorCbs").value(7.0))
                .andExpect(jsonPath("$.avisos", hasSize(2)))
                .andExpect(jsonPath("$.avisos[0]", containsString("Simples Nacional")))
                .andExpect(jsonPath("$.avisos[1]", containsString("órgão público")));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "{\"itens\":[]}                                                   | ao menos um item",
            "{}                                                               | ao menos um item",
            "{\"itens\":[{\"quantidade\":1}]}                                 | Informe o produto",
            "{\"itens\":[{\"produtoId\":99,\"quantidade\":1}]}                | Produto não encontrado",
            "{\"itens\":[{\"produtoId\":1,\"quantidade\":0}]}                 | maior que zero",
            "{\"itens\":[{\"produtoId\":1,\"quantidade\":1,\"precoUnitario\":-1}]} | negativo",
            "{\"desconto\":50.01,\"itens\":[{\"produtoId\":1,\"quantidade\":1}]} | maior que o total",
            "{\"clienteId\":99,\"itens\":[{\"produtoId\":1,\"quantidade\":1}]} | Cliente não encontrado"})
    void entradaInvalidaERecusada(String corpo, String mensagem) throws Exception {
        simular(corpo).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString(mensagem)));
    }

    @Test
    void estoqueNaoUsaASimulacao() throws Exception {
        mvc.perform(post("/tributos/simular").header(AUTHORIZATION, token("GERENTE_ESTOQUE"))
                .contentType(MediaType.APPLICATION_JSON).content(VENDA)).andExpect(status().isForbidden());
    }

    private static void semTributo(ResultActions resposta, String aviso) throws Exception {
        resposta.andExpect(status().isOk())
                .andExpect(jsonPath("$.itens[0].tributos", nullValue()))
                .andExpect(jsonPath("$.totais.totalReforma").value(0.0))
                .andExpect(jsonPath("$.avisos", hasSize(1)))
                .andExpect(jsonPath("$.avisos[0]", containsString(aviso)));
    }

    private ResultActions simular(String corpo) throws Exception {
        return mvc.perform(post("/tributos/simular").header(AUTHORIZATION, token("VENDEDOR"))
                .contentType(MediaType.APPLICATION_JSON).content(corpo));
    }

    private ResultActions configurar(String perfil, String corpo) throws Exception {
        return mvc.perform(put("/tributos/configuracao").header(AUTHORIZATION, token(perfil))
                .contentType(MediaType.APPLICATION_JSON).content(corpo));
    }

    private void emitente(String regime) {
        when(emitenteRepository.buscar()).thenReturn(Optional.of(
                new Emitente("Loja Teste", "11222333000181", "PR", "4113700",
                        "SIMPLES".equals(regime) ? 1 : 3, regime, null)));
    }

    private void produto(int id, String nome, double preco, String ncm) {
        Produto produto = new Produto(nome, "REF-" + id, dec(preco), dec("1"), "Teste", BigDecimal.valueOf(10));
        produto.setId(id);
        produto.setNcm(ncm);
        when(produtoRepository.buscarPorId(id)).thenReturn(Optional.of(produto));
    }

    private static RegraTributaria regra(String uf, String aliqCbs) {
        BigDecimal zero = BigDecimal.ZERO;
        return new RegraTributaria(1L, "12345678", uf, null, LocalDate.of(2020, 1, 1), null, "999", "999001",
                new BigDecimal(aliqCbs), new BigDecimal("2"), BigDecimal.ONE, zero, zero, zero,
                "00", BigDecimal.TEN, null, zero, zero, zero, zero);
    }
}
