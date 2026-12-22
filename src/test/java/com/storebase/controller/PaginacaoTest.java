package com.storebase.controller;

import com.storebase.ApiTestBase;
import com.storebase.model.Cliente;
import com.storebase.model.Pagina;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** T16: com page a resposta e paginada; sem page continua sendo a lista (D14). */
class PaginacaoTest extends ApiTestBase {

    @Test
    void clientesComESemPage() throws Exception {
        Cliente ana = new Cliente("Ana", "52998224725", "ana@email.com", null);
        when(clienteRepository.listarTodos()).thenReturn(List.of(ana));
        when(clienteRepository.listarPagina(1, 5, "ana")).thenReturn(new Pagina<>(List.of(ana), 6, 2, 1, 5));

        mvc.perform(get("/clientes").header(AUTHORIZATION, token("VENDEDOR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].nome").value("Ana"));
        mvc.perform(get("/clientes?page=1&size=5&search=ana").header(AUTHORIZATION, token("VENDEDOR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].nome").value("Ana"))
                .andExpect(jsonPath("$.totalElements").value(6))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.currentPage").value(1))
                .andExpect(jsonPath("$.size").value(5));
    }

    @Test
    void produtosSeguemOsPerfisDaListaInteira() throws Exception {
        mvc.perform(get("/produtos?page=0").header(AUTHORIZATION, token("VENDEDOR")))
                .andExpect(status().isOk());
        verify(produtoRepository).listarPagina(true, 0, 10, "");

        mvc.perform(get("/produtos/inativos?page=0").header(AUTHORIZATION, token("VENDEDOR")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/produtos/inativos?page=0").header(AUTHORIZATION, token("GERENTE_ESTOQUE")))
                .andExpect(status().isOk());
        verify(produtoRepository).listarPagina(false, 0, 10, "");
    }

    @Test
    void orcamentoRecusaDocumentoInvalido() throws Exception {
        mvc.perform(post("/orcamentos").header(AUTHORIZATION, token("VENDEDOR"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"cpfCnpj\":\"529.982.247-26\",\"itens\":[]}"))
                .andExpect(status().isBadRequest());
        verify(orcamentoRepository, never()).inserirOrcamento(any());
    }
}
