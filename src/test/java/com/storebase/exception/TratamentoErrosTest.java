package com.storebase.exception;

import com.storebase.ApiTestBase;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;

import java.util.Optional;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** T09 / CT12: todo erro chega como {"message": "..."}. */
class TratamentoErrosTest extends ApiTestBase {

    private static final String ADMIN = "ADMINISTRADOR";

    @Test
    void produtoInvalidoDevolve400ComMessage() throws Exception {
        mvc.perform(post("/produtos").header(AUTHORIZATION, token(ADMIN))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Mouse\",\"codigo\":\"MS-001\",\"precoVenda\":0}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Preço de venda deve ser maior que zero."));
    }

    @Test
    void clienteInvalidoDevolve400ComMessage() throws Exception {
        mvc.perform(post("/clientes").header(AUTHORIZATION, token(ADMIN))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Ana\",\"cpf\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("CPF ou CNPJ do cliente não pode ser vazio."));
    }

    @Test
    void vendaSemItensDevolve400ComMessage() throws Exception {
        mvc.perform(post("/vendas").header(AUTHORIZATION, token(ADMIN))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"itens\":[]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("O pedido de venda deve conter ao menos um item."));
    }

    @Test
    void loginInvalidoDevolve400ComMessage() throws Exception {
        when(funcionarioRepository.buscarPorLogin("ninguem")).thenReturn(Optional.empty());

        mvc.perform(post("/funcionarios/autenticar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"login\":\"ninguem\",\"senha\":\"x\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Login ou senha inválidos."));
    }

    @Test
    void erroNaoPrevistoDevolve500SemExporOMotivo() throws Exception {
        when(produtoRepository.listarTodos()).thenThrow(new IllegalStateException("detalhe interno"));

        mvc.perform(get("/produtos").header(AUTHORIZATION, token(ADMIN)))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.message").isNotEmpty())
                .andExpect(content().string(not(containsString("detalhe interno"))));
    }

    @Test
    void argumentoInvalidoSemTextoAindaDevolveMessage() throws Exception {
        when(produtoRepository.listarTodos()).thenThrow(new IllegalArgumentException());

        mvc.perform(get("/produtos").header(AUTHORIZATION, token(ADMIN)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").isNotEmpty());
    }

    @Test
    void registroDuplicadoNoBancoContinuaDevolvendo409() throws Exception {
        when(clienteRepository.buscarPorCpf("52998224725")).thenReturn(Optional.empty());
        doThrow(new DataIntegrityViolationException("uk_cpf")).when(clienteRepository).salvar(any());

        mvc.perform(post("/clientes").header(AUTHORIZATION, token(ADMIN))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Ana\",\"cpf\":\"529.982.247-25\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Já existe um registro com esses dados."));
    }

    @Test
    void jsonMalFormadoDevolve400ComMessage() throws Exception {
        mvc.perform(post("/produtos").header(AUTHORIZATION, token(ADMIN))
                        .contentType(MediaType.APPLICATION_JSON).content("{quebrado"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").isNotEmpty());
    }

    @Test
    void idComLetrasDevolve400SemMensagemTecnica() throws Exception {
        mvc.perform(get("/produtos/abc").header(AUTHORIZATION, token(ADMIN)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", not(containsString("For input string"))));
    }

    @Test
    void rotaInexistenteDevolve404ComMessage() throws Exception {
        mvc.perform(get("/nao-existe").header(AUTHORIZATION, token(ADMIN)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").isNotEmpty());
    }

    @Test
    void metodoNaoSuportadoDevolve405ComMessage() throws Exception {
        mvc.perform(patch("/produtos").header(AUTHORIZATION, token(ADMIN)))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.message").isNotEmpty());
    }
}
