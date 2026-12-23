package com.storebase.controller;

import com.storebase.ApiTestBase;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Modelos de etiqueta. */
class EtiquetaTest extends ApiTestBase {

    private static final String MODELO = "{\"nome\":\"Folha\",\"folha\":\"A4\",\"largura\":63.5,\"altura\":33.9,"
            + "\"colunas\":3,\"linhas\":8,\"margemSuperior\":13,\"margemEsquerda\":7,\"espacoHorizontal\":2.5,"
            + "\"fonte\":8,\"mostrarNome\":true,\"mostrarBarras\":true}";

    private ResultActions enviar(String corpo) throws Exception {
        return mvc.perform(post("/etiquetas/modelos").header(AUTHORIZATION, token("GERENTE_ESTOQUE"))
                .contentType(MediaType.APPLICATION_JSON).content(corpo));
    }

    @Test
    void cadastraOModeloQueCabeNaFolha() throws Exception {
        enviar(MODELO).andExpect(status().isCreated());
        verify(modeloEtiquetaRepository).inserir(any());
    }

    @Test
    void recusaModeloQueNaoCabeOuSemNada() throws Exception {
        for (String errado : List.of(MODELO.replace("\"colunas\":3", "\"colunas\":4"),
                MODELO.replace("\"linhas\":8", "\"linhas\":9"), MODELO.replace("63.5", "5"),
                MODELO.replace("\"fonte\":8", "\"fonte\":40"), MODELO.replace("\"Folha\"", "\" \""),
                MODELO.replace("\"mostrarNome\":true,\"mostrarBarras\":true", "\"mostrarLoja\":true"))) {
            enviar(errado).andExpect(status().isBadRequest());
        }
        enviar(MODELO.replace("\"colunas\":3", "\"colunas\":4"))
                .andExpect(jsonPath("$.message", containsString("não cabem")));
        verify(modeloEtiquetaRepository, never()).inserir(any());
    }

    @Test
    void soQuemTemATelaUsa() throws Exception {
        mvc.perform(get("/etiquetas/modelos").header(AUTHORIZATION, token("VENDEDOR")))
                .andExpect(status().isForbidden());
    }
}
