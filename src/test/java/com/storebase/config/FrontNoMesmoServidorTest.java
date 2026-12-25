package com.storebase.config;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import jakarta.servlet.http.HttpServletRequest;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class FrontNoMesmoServidorTest {

    @TempDir
    Path pasta;

    private FrontNoMesmoServidor.Filtro filtro;

    @BeforeEach
    void montar() throws Exception {
        Path dist = Files.createDirectories(pasta.resolve("dist/assets")).getParent();
        Files.writeString(dist.resolve("index.html"), "<html>inicio</html>");
        Files.writeString(dist.resolve("assets/app.js"), "codigo");
        Files.writeString(pasta.resolve("segredo.txt"), "segredo");
        filtro = new FrontNoMesmoServidor.Filtro(dist);
    }

    private record Saida(MockHttpServletResponse resposta, MockFilterChain cadeia) {}

    private Saida pedir(String metodo, String caminho) throws Exception {
        MockHttpServletRequest pedido = new MockHttpServletRequest(metodo, caminho);
        pedido.setServletPath(caminho);
        MockHttpServletResponse resposta = new MockHttpServletResponse();
        MockFilterChain cadeia = new MockFilterChain();
        filtro.doFilter(pedido, resposta, cadeia);
        return new Saida(resposta, cadeia);
    }

    @Test
    void apiSegueSemOPrefixo() throws Exception {
        HttpServletRequest repassado = (HttpServletRequest) pedir("POST", "/api/funcionarios/autenticar")
                .cadeia().getRequest();
        assertEquals("/funcionarios/autenticar", repassado.getRequestURI());
        assertEquals("/funcionarios/autenticar", repassado.getServletPath());
    }

    @Test
    void apiDeConsultaPorChaveNaoPerdeOPrefixo() throws Exception {
        HttpServletRequest repassado = (HttpServletRequest) pedir("GET", "/api/v1/produtos").cadeia().getRequest();
        assertEquals("/api/v1/produtos", repassado.getRequestURI());
    }

    @Test
    void telaDoReactRecebeOIndexSemChegarNaApi() throws Exception {
        Saida saida = pedir("GET", "/clientes");
        assertEquals("<html>inicio</html>", saida.resposta().getContentAsString());
        assertNull(saida.cadeia().getRequest());
    }

    @Test
    void arquivoDoBuildSaiComoEsta() throws Exception {
        assertEquals("codigo", pedir("GET", "/assets/app.js").resposta().getContentAsString());
        assertEquals(404, pedir("GET", "/assets/nao-existe.js").resposta().getStatus());
    }

    @Test
    void naoSaiDaPastaDoFront() throws Exception {
        Saida saida = pedir("GET", "/../segredo.txt");
        assertEquals(404, saida.resposta().getStatus());
        assertEquals("", saida.resposta().getContentAsString());
    }
}
