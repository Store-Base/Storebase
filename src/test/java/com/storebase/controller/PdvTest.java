package com.storebase.controller;

import com.storebase.ApiTestBase;
import com.storebase.model.Autorizacao;
import com.storebase.model.Funcionario;
import com.storebase.model.Produto;
import com.storebase.model.Venda;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** PDV: central de atalhos, senha do gerente e venda em mais de uma forma de pagamento. */
class PdvTest extends ApiTestBase {

    @Autowired
    private PasswordEncoder passwordEncoder;

    @BeforeEach
    void produto() {
        Produto produto = new Produto();
        produto.setId(10);
        produto.setNome("Cabo");
        produto.setPrecoVenda(new BigDecimal("50.00"));
        produto.setQuantidadeEstoque(BigDecimal.valueOf(20));
        when(produtoRepository.buscarPorId(10)).thenReturn(Optional.of(produto));
        when(produtoRepository.movimentarEstoque(anyInt(), any(), any())).thenReturn(1);
        when(vendaRepository.inserirPedido(any())).thenReturn(7);
    }

    private ResultActions enviar(String cargo, String caminho, String json) throws Exception {
        return mvc.perform(post(caminho).header("Authorization", token(cargo))
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private static String venda(String extra) {
        return "{\"formaPagamento\":\"PIX\",\"itens\":[{\"produtoId\":10,\"quantidade\":2}]" + extra + "}";
    }

    @Test
    void vendaDivididaGravaCadaFormaEOTroco() throws Exception {
        enviar("VENDEDOR", "/vendas", venda(",\"valorRecebido\":50,\"pagamentos\":["
                + "{\"formaPagamento\":\"DINHEIRO\",\"valor\":30},{\"formaPagamento\":\"PIX\",\"valor\":70}]"))
                .andExpect(status().isCreated());

        ArgumentCaptor<Venda> gravada = ArgumentCaptor.forClass(Venda.class);
        verify(vendaRepository).inserirPedido(gravada.capture());
        org.junit.jupiter.api.Assertions.assertEquals("VARIAS", gravada.getValue().getFormaPagamento());
        org.junit.jupiter.api.Assertions.assertEquals(new BigDecimal("20.00"), gravada.getValue().getTroco());
        verify(vendaRepository).inserirPagamento(7, new Venda.Pagamento("DINHEIRO", new BigDecimal("30.00")));
        verify(vendaRepository).inserirPagamento(7, new Venda.Pagamento("PIX", new BigDecimal("70.00")));
    }

    @Test
    void asFormasPrecisamSomarOTotal() throws Exception {
        enviar("VENDEDOR", "/vendas", venda(",\"pagamentos\":["
                + "{\"formaPagamento\":\"DINHEIRO\",\"valor\":30},{\"formaPagamento\":\"PIX\",\"valor\":60}]"))
                .andExpect(status().isBadRequest());
        verify(vendaRepository, never()).inserirPedido(any());
    }

    @Test
    void valorRecebidoMenorQueAParteEmDinheiroERecusado() throws Exception {
        enviar("VENDEDOR", "/vendas", "{\"formaPagamento\":\"DINHEIRO\",\"valorRecebido\":80,"
                + "\"itens\":[{\"produtoId\":10,\"quantidade\":2}]}").andExpect(status().isBadRequest());
    }

    private Funcionario gerente(String cargo) {
        Funcionario gerente = funcionario(cargo);
        gerente.setId(2);
        gerente.setNome("Gerente");
        gerente.setSenha(passwordEncoder.encode("senha-forte"));
        when(funcionarioRepository.buscarPorLogin("gerente")).thenReturn(Optional.of(gerente));
        return gerente;
    }

    private static final String PEDIDO = "{\"acao\":\"DESCONTO\",\"login\":\"gerente\",\"senha\":\"senha-forte\","
            + "\"motivo\":\"cliente antigo\",\"desconto\":20,"
            + "\"itens\":[{\"produtoId\":10,\"quantidade\":2,\"descontoUnitario\":0}]}";

    @Test
    void soAdministradorOuAutorizadorDaASenha() throws Exception {
        gerente("VENDEDOR");
        enviar("VENDEDOR", "/autorizacoes", PEDIDO).andExpect(status().isBadRequest());

        when(autorizacaoRepository.autorizadores()).thenReturn(List.of(2));
        when(autorizacaoRepository.inserir(eq(Autorizacao.Acao.DESCONTO), eq(1), eq(2), eq("cliente antigo"), any(),
                eq("20.00|10:2:0.00"))).thenReturn(5);
        enviar("VENDEDOR", "/autorizacoes", PEDIDO).andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(5));
    }

    @Test
    void senhaErradaNaoDerrubaASessaoDeQuemPediu() throws Exception {
        gerente("ADMINISTRADOR");
        enviar("VENDEDOR", "/autorizacoes", PEDIDO.replace("senha-forte", "outra"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void descontoAcimaDoLimiteSoPassaComAutorizacaoDaMesmaVenda() throws Exception {
        Produto produto = produtoRepository.buscarPorId(10).orElseThrow();
        produto.setCategoria("Cabos");
        when(categoriaRepository.buscarLimites()).thenReturn(Map.of("Cabos", new BigDecimal("5")));

        enviar("VENDEDOR", "/vendas", venda(",\"desconto\":20")).andExpect(status().isBadRequest());

        when(autorizacaoRepository.usar(eq(5), eq(Autorizacao.Acao.DESCONTO), eq(1), eq("20.00|10:2:0.00"), eq(7)))
                .thenReturn(1);
        enviar("VENDEDOR", "/vendas", venda(",\"desconto\":20,\"autorizacaoId\":5")).andExpect(status().isCreated());
        // Outro desconto, mesma autorizacao.
        enviar("VENDEDOR", "/vendas", venda(",\"desconto\":30,\"autorizacaoId\":5")).andExpect(status().isBadRequest());
    }

    @Test
    void soOAdministradorEscolheQuemAutoriza() throws Exception {
        mvc.perform(put("/autorizacoes/configuracao").header("Authorization", token("VENDEDOR"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"autorizadores\":[1]}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void atalhosRepetidosOuDoNavegadorSaoRecusados() throws Exception {
        for (String corpo : List.of("{\"CONSULTA_PRECO\":\"F2\"}", "{\"CONSULTA_PRECO\":\"F5\"}",
                "{\"CONSULTA_PRECO\":\"Ctrl+W\"}", "{\"OUTRO\":\"F6\"}")) {
            mvc.perform(put("/atalhos").header("Authorization", token("ADMINISTRADOR"))
                            .contentType(MediaType.APPLICATION_JSON).content(corpo))
                    .andExpect(status().isBadRequest());
        }
        verify(atalhoRepository, never()).substituir(any());
        mvc.perform(put("/atalhos").header("Authorization", token("ADMINISTRADOR"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"CONSULTA_PRECO\":\"F6\"}"))
                .andExpect(status().isOk());
        verify(atalhoRepository).substituir(Map.of("CONSULTA_PRECO", "F6"));
    }

    @Test
    void todosLeemOsAtalhosMasSoQuemTemATelaTroca() throws Exception {
        mvc.perform(get("/atalhos").header("Authorization", token("VENDEDOR")))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].tecla").value("F4"));
        mvc.perform(put("/atalhos").header("Authorization", token("VENDEDOR"))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
    }
}
