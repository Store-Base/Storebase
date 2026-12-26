package com.storebase.controller;

import static com.storebase.Valores.dec;
import com.storebase.ApiTestBase;
import com.storebase.model.Produto;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** CT22 e CT23 pela API: produto inativo e a mesma situacao em Estoque e Relatorios. */
class ProdutoAtivoEstoqueTest extends ApiTestBase {

    private static Produto produto(int id, int quantidade, int minimo, boolean ativo) {
        Produto p = new Produto("Mouse", "MS-" + id, dec("89.90"), dec("55"), "Periféricos", java.math.BigDecimal.valueOf(quantidade));
        p.setId(id);
        p.setEstoqueMinimo(java.math.BigDecimal.valueOf(minimo));
        p.setAtivo(ativo);
        return p;
    }

    @Test
    void minimo50Com30UnidadesApareceComoBaixo() throws Exception {
        List<Produto> produtos = List.of(produto(1, 30, 50, true), produto(2, 7, 10, true));
        when(produtoRepository.listarTodos()).thenReturn(produtos);
        when(relatorioRepository.listarEstoque()).thenReturn(produtos);

        mvc.perform(get("/estoque").header(AUTHORIZATION, token("GERENTE_ESTOQUE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].status").value("BAIXO"))
                .andExpect(jsonPath("$.items[0].estoqueMinimo").value(50))
                .andExpect(jsonPath("$.items[1].status").value("BAIXO"))
                .andExpect(jsonPath("$.alertas.length()").value(2));
        mvc.perform(get("/relatorios/estoque").header(AUTHORIZATION, token("ADMINISTRADOR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("BAIXO"))
                .andExpect(jsonPath("$[1].status").value("BAIXO"));
    }

    @Test
    void estoqueBaixoSemLimiteUsaOMinimoDeCadaProduto() throws Exception {
        when(produtoRepository.listarTodos())
                .thenReturn(List.of(produto(1, 30, 50, true), produto(2, 12, 10, true), produto(3, 1, 10, true)));

        mvc.perform(get("/produtos/estoque-baixo").header(AUTHORIZATION, token("GERENTE_ESTOQUE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").value(3))
                .andExpect(jsonPath("$[1].id").value(1));
    }

    @Test
    void reativarExigeProdutoExistenteEPerfil() throws Exception {
        when(produtoRepository.buscarPorId(1)).thenReturn(Optional.of(produto(1, 5, 10, false)));

        mvc.perform(patch("/produtos/1/reativar").header(AUTHORIZATION, token("VENDEDOR")))
                .andExpect(status().isForbidden());
        mvc.perform(patch("/produtos/99/reativar").header(AUTHORIZATION, token("GERENTE_ESTOQUE")))
                .andExpect(status().isBadRequest());
        verify(produtoRepository, never()).reativar(anyInt());

        mvc.perform(patch("/produtos/1/reativar").header(AUTHORIZATION, token("GERENTE_ESTOQUE")))
                .andExpect(status().isNoContent());
        verify(produtoRepository).reativar(1);
    }

    @Test
    void vendedorNaoListaInativos() throws Exception {
        mvc.perform(get("/produtos/inativos").header(AUTHORIZATION, token("VENDEDOR")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/produtos/inativos").header(AUTHORIZATION, token("GERENTE_ESTOQUE")))
                .andExpect(status().isOk());
    }

    @Test
    void produtoInativoNaoPodeSerVendido() throws Exception {
        when(produtoRepository.buscarPorId(1)).thenReturn(Optional.of(produto(1, 5, 10, false)));

        mvc.perform(post("/vendas").header(AUTHORIZATION, token("VENDEDOR"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"funcionarioId\":1,\"formaPagamento\":\"PIX\","
                                + "\"itens\":[{\"produtoId\":1,\"quantidade\":1}]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("inativo")));
        verify(vendaRepository, never()).inserirPedido(any());
    }

    @Test
    void codigoDeBarrasInexistenteDevolve404SemCorpo() throws Exception {
        when(produtoRepository.buscarPorCodigoBarras("789")).thenReturn(Optional.of(produto(1, 5, 10, true)));

        mvc.perform(get("/produtos/codigo-barras/789").header(AUTHORIZATION, token("VENDEDOR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1));
        mvc.perform(get("/produtos/codigo-barras/000").header(AUTHORIZATION, token("VENDEDOR")))
                .andExpect(status().isNotFound())
                .andExpect(content().string(""));
    }
}
