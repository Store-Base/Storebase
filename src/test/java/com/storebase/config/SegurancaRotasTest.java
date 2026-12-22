package com.storebase.config;

import com.storebase.ApiTestBase;
import com.storebase.model.Funcionario;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.springframework.http.HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.http.HttpHeaders.ORIGIN;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** CT10 e CT11: 401 sem token, 403 com perfil errado e acesso por perfil. */
class SegurancaRotasTest extends ApiTestBase {

    @Test
    void semTokenDevolve401ComMessage() throws Exception {
        mvc.perform(get("/produtos"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").isNotEmpty());
    }

    @Test
    void tokenInvalidoDevolve401ComMessage() throws Exception {
        mvc.perform(get("/produtos").header(AUTHORIZATION, "Bearer lixo"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").isNotEmpty());
    }

    @Test
    void resposta401MantemOsCabecalhosDeCors() throws Exception {
        // Sem o cabecalho o navegador esconde o 401 e o front nao volta ao login.
        mvc.perform(get("/produtos").header(ORIGIN, "http://localhost:5173"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:5173"));
    }

    @Test
    void vendedorEmFuncionariosDevolve403ComMessage() throws Exception {
        mvc.perform(get("/funcionarios").header(AUTHORIZATION, token("VENDEDOR")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").isNotEmpty());
    }

    @Test
    void vendedorConsultaProdutos() throws Exception {
        for (String rota : List.of("/produtos", "/produtos/buscar?nome=mouse")) {
            mvc.perform(get(rota).header(AUTHORIZATION, token("VENDEDOR")))
                    .andExpect(status().isOk());
        }
    }

    @Test
    void vendedorNaoAlteraProdutos() throws Exception {
        mvc.perform(delete("/produtos/1").header(AUTHORIZATION, token("VENDEDOR")))
                .andExpect(status().isForbidden());
    }

    @Test
    void listaDeFuncionariosNaoTrazASenha() throws Exception {
        when(funcionarioRepository.listarTodos())
                .thenReturn(List.of(new Funcionario("Ana", "VENDEDOR", "ana", "$2a$10$hash")));

        mvc.perform(get("/funcionarios").header(AUTHORIZATION, token("ADMINISTRADOR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].login").value("ana"))
                .andExpect(jsonPath("$[0].senha").doesNotExist());
    }
}
