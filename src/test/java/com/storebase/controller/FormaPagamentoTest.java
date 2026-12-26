package com.storebase.controller;

import static com.storebase.Valores.dec;
import com.storebase.ApiTestBase;
import com.storebase.model.FormaPagamento;
import com.storebase.model.Produto;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import java.util.List;
import java.util.Optional;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Cadastro das formas de pagamento e o uso delas na venda. */
class FormaPagamentoTest extends ApiTestBase {

    private ResultActions cadastrar(String cargo, String corpo) throws Exception {
        return mvc.perform(post("/formas-pagamento").header(AUTHORIZATION, token(cargo))
                .contentType(MediaType.APPLICATION_JSON).content(corpo));
    }

    private ResultActions atualizar(String codigo, String corpo) throws Exception {
        return mvc.perform(put("/formas-pagamento/" + codigo).header(AUTHORIZATION, token("ADMINISTRADOR"))
                .contentType(MediaType.APPLICATION_JSON).content(corpo));
    }

    private ResultActions vender(String forma, int parcelas) throws Exception {
        Produto produto = new Produto("Mouse", "MS-001", dec("100"), dec("55"), null, java.math.BigDecimal.valueOf(5));
        produto.setId(1);
        when(produtoRepository.buscarPorId(1)).thenReturn(Optional.of(produto));
        when(produtoRepository.movimentarEstoque(anyInt(), any(), any())).thenReturn(1);
        return mvc.perform(post("/vendas").header(AUTHORIZATION, token("VENDEDOR"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"funcionarioId\":1,\"formaPagamento\":\"" + forma + "\",\"parcelas\":" + parcelas
                        + ",\"itens\":[{\"produtoId\":1,\"quantidade\":1}]}"));
    }

    @Test
    void codigoSaiDoNomeSemAcentos() throws Exception {
        cadastrar("ADMINISTRADOR", "{\"nome\":\" Vale-refeição (loja) \",\"maximoParcelas\":3}")
                .andExpect(status().isCreated()).andExpect(jsonPath("$.codigo").value("VALE_REFEICAO_LOJA"));

        verify(formaPagamentoRepository).inserir(
                new FormaPagamento("VALE_REFEICAO_LOJA", "Vale-refeição (loja)", 3, true));
    }

    @Test
    void soOAdministradorCadastraETodosConsultam() throws Exception {
        cadastrar("VENDEDOR", "{\"nome\":\"Cheque\"}").andExpect(status().isForbidden());
        mvc.perform(get("/formas-pagamento").header(AUTHORIZATION, token("VENDEDOR"))).andExpect(status().isOk());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "{\"nome\":\"\"} | Informe o nome",
            "{\"nome\":\"!!\"} | letras ou números",
            "{\"nome\":\"boleto\"} | Já existe",
            "{\"nome\":\"Bolêto\"} | parecido demais",
            "{\"nome\":\"Cheque\",\"maximoParcelas\":0} | entre 1 e 12",
            "{\"nome\":\"Cheque\",\"maximoParcelas\":13} | entre 1 e 12"})
    void recusaCadastroInvalido(String corpo, String mensagem) throws Exception {
        cadastrar("ADMINISTRADOR", corpo).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString(mensagem)));
        verify(formaPagamentoRepository, never()).inserir(any());
    }

    @Test
    void desativaSemPerderOsOutrosDados() throws Exception {
        atualizar("BOLETO", "{\"ativo\":false}").andExpect(status().isNoContent());

        verify(formaPagamentoRepository).atualizar(new FormaPagamento("BOLETO", "Boleto", 12, false));
    }

    @Test
    void aUltimaFormaAtivaNaoPodeSerDesativada() throws Exception {
        when(formaPagamentoRepository.listar()).thenReturn(List.of(
                new FormaPagamento("PIX", "PIX", 1, true), new FormaPagamento("BOLETO", "Boleto", 12, false)));

        atualizar("PIX", "{\"ativo\":false}").andExpect(status().isBadRequest());
        verify(formaPagamentoRepository, never()).atualizar(any());
    }

    @Test
    void vendaRespeitaAFormaCadastrada() throws Exception {
        when(formaPagamentoRepository.buscar("CREDIARIO"))
                .thenReturn(Optional.of(new FormaPagamento("CREDIARIO", "Crediário", 3, true)));
        vender("CREDIARIO", 3).andExpect(status().isCreated());
        vender("CREDIARIO", 4).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("entre 1 e 3")));

        when(formaPagamentoRepository.buscar("CREDIARIO"))
                .thenReturn(Optional.of(new FormaPagamento("CREDIARIO", "Crediário", 3, false)));
        vender("CREDIARIO", 1).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("desativada")));
    }
}
