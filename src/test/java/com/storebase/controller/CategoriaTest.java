package com.storebase.controller;

import com.storebase.ApiTestBase;
import com.storebase.model.Categoria;
import com.storebase.model.Produto;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import java.math.BigDecimal;
import java.util.Optional;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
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

/** Cadastro de categorias e a categoria escolhida no produto. */
class CategoriaTest extends ApiTestBase {

    private static final String CORPO = "{\"nome\":\" Áudio \",\"limiteDesconto\":12.5}";

    private void existente(int produtos) {
        Categoria audio = new Categoria(4, "Áudio", null, produtos);
        when(categoriaRepository.buscarPorId(4)).thenReturn(Optional.of(audio));
        when(categoriaRepository.buscarPorNome("Áudio")).thenReturn(Optional.of(audio));
    }

    private ResultActions cadastrar(String cargo, String corpo) throws Exception {
        return mvc.perform(post("/categorias").header(AUTHORIZATION, token(cargo))
                .contentType(MediaType.APPLICATION_JSON).content(corpo));
    }

    @Test
    void cadastraComNomeSemEspacosNasPontas() throws Exception {
        cadastrar("GERENTE_ESTOQUE", CORPO).andExpect(status().isCreated());

        ArgumentCaptor<Categoria> gravada = ArgumentCaptor.forClass(Categoria.class);
        verify(categoriaRepository).inserir(gravada.capture());
        assertEquals("Áudio", gravada.getValue().nome());
        assertEquals(new BigDecimal("12.50"), gravada.getValue().limiteDesconto());
    }

    @Test
    void vendedorSoConsulta() throws Exception {
        mvc.perform(get("/categorias").header(AUTHORIZATION, token("VENDEDOR"))).andExpect(status().isOk());
        cadastrar("VENDEDOR", CORPO).andExpect(status().isForbidden());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "{\"nome\":\" \"} | nome",
            "{\"nome\":\"Áudio\"} | Já existe",
            "{\"nome\":\"Jogos\",\"limiteDesconto\":-1} | entre 0% e 100%",
            "{\"nome\":\"Jogos\",\"limiteDesconto\":100.01} | entre 0% e 100%"})
    void recusaCadastroInvalido(String corpo, String mensagem) throws Exception {
        existente(0);
        cadastrar("ADMINISTRADOR", corpo).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString(mensagem)));
        verify(categoriaRepository, never()).inserir(any());
    }

    @Test
    void editaMantendoOProprioNome() throws Exception {
        existente(3);
        mvc.perform(put("/categorias/4").header(AUTHORIZATION, token("ADMINISTRADOR"))
                .contentType(MediaType.APPLICATION_JSON).content(CORPO)).andExpect(status().isNoContent());
    }

    @Test
    void soExcluiSemProduto() throws Exception {
        existente(1);
        mvc.perform(delete("/categorias/4").header(AUTHORIZATION, token("ADMINISTRADOR")))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message", containsString("1 produto")));
        verify(categoriaRepository, never()).excluir(anyInt());

        existente(0);
        mvc.perform(delete("/categorias/4").header(AUTHORIZATION, token("ADMINISTRADOR")))
                .andExpect(status().isNoContent());
        verify(categoriaRepository).excluir(4);
    }

    private ResultActions salvarProduto(String categoria) throws Exception {
        return mvc.perform(post("/produtos").header(AUTHORIZATION, token("ADMINISTRADOR"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"nome\":\"Fone\",\"codigo\":\"FN-1\",\"precoVenda\":50,\"categoria\":\"" + categoria + "\"}"));
    }

    @Test
    void produtoUsaONomeDaCategoriaCadastrada() throws Exception {
        when(categoriaRepository.buscarPorNome("áudio"))
                .thenReturn(Optional.of(new Categoria(4, "Áudio", null, 0)));
        salvarProduto("áudio").andExpect(status().isCreated());

        ArgumentCaptor<Produto> produto = ArgumentCaptor.forClass(Produto.class);
        verify(produtoRepository).salvar(produto.capture());
        assertEquals("Áudio", produto.getValue().getCategoria());
    }

    @Test
    void produtoComCategoriaForaDoCadastroERecusadoESemCategoriaPassa() throws Exception {
        salvarProduto("Jogos").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("Jogos")));
        verify(produtoRepository, never()).salvar(any());

        salvarProduto("").andExpect(status().isCreated());
        ArgumentCaptor<Produto> produto = ArgumentCaptor.forClass(Produto.class);
        verify(produtoRepository).salvar(produto.capture());
        assertNull(produto.getValue().getCategoria());
    }
}
