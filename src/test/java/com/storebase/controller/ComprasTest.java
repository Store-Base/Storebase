package com.storebase.controller;

import com.storebase.ApiTestBase;
import com.storebase.model.Fornecedor;
import com.storebase.model.PedidoCompra;
import com.storebase.model.Produto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static com.storebase.Valores.dec;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Fornecedores, pedidos de compra e o recebimento pela entrada por nota. */
class ComprasTest extends ApiTestBase {

    private static final Fornecedor ATIVO = new Fornecedor(7, "Distribuidora", "11222333000181", null, null, null,
            null, true);

    @BeforeEach
    void cadastros() {
        Produto mouse = new Produto("Mouse", "MS-001", dec("100"), dec("45"), "Periféricos", BigDecimal.valueOf(1));
        mouse.setId(1);
        when(produtoRepository.buscarPorId(1)).thenReturn(Optional.of(mouse));
        when(produtoRepository.movimentarEstoque(anyInt(), any(), any())).thenReturn(1);
        when(fornecedorRepository.buscarPorId(7)).thenReturn(Optional.of(ATIVO));
        when(pedidoCompraRepository.inserir(anyInt(), any(), any(), anyInt())).thenReturn(5);
    }

    private ResultActions enviar(String rota, String corpo) throws Exception {
        return mvc.perform(post(rota).header(AUTHORIZATION, token("GERENTE_ESTOQUE"))
                .contentType(MediaType.APPLICATION_JSON).content(corpo));
    }

    private static PedidoCompra pedido(PedidoCompra.Status status) {
        return new PedidoCompra(5, 7, "Distribuidora", "11222333000181", LocalDateTime.now(), null, status, null,
                null, "Teste", BigDecimal.TEN, List.of());
    }

    @Test
    void cadastraFornecedorConferindoNomeDocumentoEEmail() throws Exception {
        enviar("/fornecedores", "{\"nome\":\" \"}").andExpect(status().isBadRequest());
        enviar("/fornecedores", "{\"nome\":\"A\",\"documento\":\"123\"}").andExpect(status().isBadRequest());
        enviar("/fornecedores", "{\"nome\":\"A\",\"email\":\"sem-arroba\"}").andExpect(status().isBadRequest());
        when(fornecedorRepository.buscarPorDocumento("11222333000181")).thenReturn(Optional.of(ATIVO));
        enviar("/fornecedores", "{\"nome\":\"Outro\",\"documento\":\"11.222.333/0001-81\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("Distribuidora")));
        verify(fornecedorRepository, never()).inserir(any());
        enviar("/fornecedores", "{\"nome\":\"Outro\"}").andExpect(status().isCreated());
    }

    @Test
    void naoExcluiFornecedorComHistorico() throws Exception {
        when(fornecedorRepository.temMovimento(7)).thenReturn(true);
        mvc.perform(delete("/fornecedores/7").header(AUTHORIZATION, token("GERENTE_ESTOQUE")))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message", containsString("inativo")));
        verify(fornecedorRepository, never()).excluir(anyInt());
    }

    @Test
    void registraPedidoERecusaOIncompleto() throws Exception {
        String item = "{\"produtoId\":1,\"quantidade\":3,\"custoUnitario\":40}";
        enviar("/pedidos-compra", "{\"itens\":[" + item + "]}").andExpect(status().isBadRequest());
        enviar("/pedidos-compra", "{\"fornecedorId\":7,\"itens\":[]}").andExpect(status().isBadRequest());
        enviar("/pedidos-compra", "{\"fornecedorId\":7,\"itens\":[" + item + "," + item + "]}")
                .andExpect(status().isBadRequest());
        enviar("/pedidos-compra", "{\"fornecedorId\":7,\"itens\":[" + item.replace(":3", ":0") + "]}")
                .andExpect(status().isBadRequest());
        enviar("/pedidos-compra", "{\"fornecedorId\":7,\"previsao\":\"2000-01-01\",\"itens\":[" + item + "]}")
                .andExpect(status().isBadRequest());
        verify(pedidoCompraRepository, never()).inserir(anyInt(), any(), any(), anyInt());
        enviar("/pedidos-compra", "{\"fornecedorId\":7,\"itens\":[" + item + "]}")
                .andExpect(status().isCreated()).andExpect(jsonPath("$.id").value(5));
        verify(pedidoCompraRepository).inserirItem(5, new PedidoCompra.ItemEntrada(1, BigDecimal.valueOf(3), dec("40.00")));
    }

    @Test
    void aEntradaRecebeOPedidoDoMesmoFornecedor() throws Exception {
        String nota = "{\"numero\":\"1\",\"fornecedor\":\"Distribuidora\",\"pedidoCompraId\":5,"
                + "\"itens\":[{\"produtoId\":1,\"quantidade\":3,\"valorTotal\":120}]";
        when(pedidoCompraRepository.buscarPorId(5)).thenReturn(Optional.of(pedido(PedidoCompra.Status.CANCELADO)));
        enviar("/entradas", nota + "}").andExpect(status().isBadRequest());
        when(pedidoCompraRepository.buscarPorId(5)).thenReturn(Optional.of(pedido(PedidoCompra.Status.ABERTO)));
        enviar("/entradas", nota + ",\"documentoFornecedor\":\"12345678000195\"}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("outro fornecedor")));
        verify(entradaNotaRepository, never()).inserir(any(), any(), anyInt(), anyInt());

        when(entradaNotaRepository.inserir(any(), any(), anyInt(), anyInt())).thenReturn(3);
        when(pedidoCompraRepository.encerrar(5, PedidoCompra.Status.RECEBIDO, 3)).thenReturn(true);
        enviar("/entradas", nota + "}").andExpect(status().isCreated());
        verify(entradaNotaRepository).inserir(any(), any(), org.mockito.ArgumentMatchers.eq(7), anyInt());
        verify(pedidoCompraRepository).encerrar(5, PedidoCompra.Status.RECEBIDO, 3);
        verify(fornecedorRepository, never()).inserir(any());
    }

    @Test
    void soQuemTemATelaPede() throws Exception {
        String vendedor = token("VENDEDOR");
        mvc.perform(get("/fornecedores").header(AUTHORIZATION, vendedor)).andExpect(status().isForbidden());
        mvc.perform(get("/pedidos-compra/sugestoes").header(AUTHORIZATION, vendedor))
                .andExpect(status().isForbidden());
    }
}
