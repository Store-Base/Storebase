package com.storebase.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.http.MediaType;
import org.springframework.http.MediaTypeFactory;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;

/**
 * Serve o front ja compilado (storebase-web/dist) junto com a API, para o sistema rodar num processo so. Liga
 * apenas quando storebase.front.dir e informado; no desenvolvimento o front continua no Vite. Com ele ligado,
 * a API fica em /api, como no Vite, e todo o resto e tela ou arquivo do front.
 */
@Configuration
@ConditionalOnProperty("storebase.front.dir")
public class FrontNoMesmoServidor {

    @Bean
    FilterRegistrationBean<Filtro> filtroDoFront(@Value("${storebase.front.dir}") String pasta) {
        Path raiz = Path.of(pasta).toAbsolutePath().normalize();
        if (!Files.isRegularFile(raiz.resolve("index.html"))) {
            throw new IllegalStateException("Não há index.html em " + raiz + ". Rode npm run build em storebase-web.");
        }
        FilterRegistrationBean<Filtro> registro = new FilterRegistrationBean<>(new Filtro(raiz));
        registro.setOrder(Ordered.HIGHEST_PRECEDENCE); // antes do Spring Security
        return registro;
    }

    static final class Filtro extends OncePerRequestFilter {

        private final Path raiz;

        Filtro(Path raiz) {
            this.raiz = raiz;
        }

        @Override
        protected void doFilterInternal(HttpServletRequest pedido, HttpServletResponse resposta, FilterChain cadeia)
                throws ServletException, IOException {
            String caminho = pedido.getRequestURI().substring(pedido.getContextPath().length());
            // A API de consulta (chave) e a unica que ja nasce em /api/v1: passa como veio.
            if (caminho.equals("/api/v1") || caminho.startsWith("/api/v1/")) {
                cadeia.doFilter(pedido, resposta);
            } else if (caminho.startsWith("/api/")) {
                cadeia.doFilter(semPrefixo(pedido), resposta);
            } else if ("GET".equals(pedido.getMethod()) || "HEAD".equals(pedido.getMethod())) {
                entregar(pedido, resposta);
            } else {
                cadeia.doFilter(pedido, resposta); // continua exigindo token, como sempre
            }
        }

        private static HttpServletRequest semPrefixo(HttpServletRequest pedido) {
            String contexto = pedido.getContextPath();
            String uri = contexto + pedido.getRequestURI().substring(contexto.length() + "/api".length());
            String servlet = pedido.getServletPath().replaceFirst("^/api", "");
            return new HttpServletRequestWrapper(pedido) {
                @Override
                public String getRequestURI() {
                    return uri;
                }

                @Override
                public String getServletPath() {
                    return servlet;
                }

                @Override
                public StringBuffer getRequestURL() {
                    return new StringBuffer(super.getRequestURL().toString().replaceFirst("/api/", "/"));
                }
            };
        }

        /** Arquivo que existe sai como esta; endereco sem extensao e tela do React e recebe o index.html. */
        private void entregar(HttpServletRequest pedido, HttpServletResponse resposta) throws IOException {
            String caminho = pedido.getServletPath().replaceFirst("^/+", "");
            Path arquivo = arquivoDe(caminho);
            if (arquivo == null) {
                if (caminho.substring(caminho.lastIndexOf('/') + 1).contains(".")) {
                    resposta.setStatus(HttpServletResponse.SC_NOT_FOUND);
                    return;
                }
                arquivo = raiz.resolve("index.html");
            }
            resposta.setContentType(MediaTypeFactory.getMediaType(arquivo.getFileName().toString())
                    .orElse(MediaType.APPLICATION_OCTET_STREAM).toString());
            // Os nomes em assets/ mudam a cada build; o resto e sempre conferido de novo.
            resposta.setHeader("Cache-Control", arquivo.startsWith(raiz.resolve("assets"))
                    ? "max-age=31536000, immutable" : "no-cache");
            resposta.setHeader("X-Content-Type-Options", "nosniff");
            // So o proprio sistema abre as telas num quadro, na tela dividida.
            resposta.setHeader("X-Frame-Options", "SAMEORIGIN");
            resposta.setContentLengthLong(Files.size(arquivo));
            if ("GET".equals(pedido.getMethod())) {
                Files.copy(arquivo, resposta.getOutputStream());
            }
        }

        private Path arquivoDe(String caminho) {
            try {
                Path arquivo = raiz.resolve(caminho).normalize();
                return arquivo.startsWith(raiz) && Files.isRegularFile(arquivo) ? arquivo : null;
            } catch (InvalidPathException e) {
                return null;
            }
        }
    }
}
