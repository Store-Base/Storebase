package com.storebase.api;

import com.storebase.repository.EmpresaRepository;
import com.storebase.util.Contexto;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Optional;

/**
 * Entrada da API /api/v1: troca a chave pela empresa dela e pelo que pode consultar. Nao e um componente para nao
 * valer nas rotas do sistema.
 */
public class ChaveApiFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(ChaveApiFilter.class);
    static final String ATRIBUTO = "storebase.chaveApi";

    private final ChaveApiService chaves;
    private final EmpresaRepository empresas;

    public ChaveApiFilter(ChaveApiService chaves, EmpresaRepository empresas) {
        this.chaves = chaves;
        this.empresas = empresas;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest pedido, HttpServletResponse resposta, FilterChain cadeia)
            throws ServletException, IOException {
        String cabecalho = pedido.getHeader("Authorization");
        Contexto.limpar();
        Optional<ChaveApi> achada = cabecalho != null && cabecalho.startsWith("Bearer ")
                ? chaves.conferir(cabecalho.substring(7).strip()) : Optional.empty();
        if (achada.isEmpty()) {
            escrever(resposta, 401, "Chave de API ausente, inválida ou cancelada.");
            return;
        }
        ChaveApi chave = achada.get();
        String caminho = pedido.getRequestURI() + (pedido.getQueryString() == null ? ""
                : "?" + pedido.getQueryString());
        try {
            if (!chaves.dentroDoLimite(chave)) {
                resposta.setHeader("Retry-After", "60");
                escrever(resposta, 429, "Limite de " + chave.limiteMinuto() + " chamadas por minuto. Espere um pouco.");
                return;
            }
            Contexto.usar(local(chave.empresaId()));
            pedido.setAttribute(ATRIBUTO, chave);
            SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                    "api:" + chave.id(), null, chave.recursos().stream()
                    .map(recurso -> new SimpleGrantedAuthority("API_" + recurso.name())).toList()));
            cadeia.doFilter(pedido, resposta);
        } finally {
            Contexto.limpar();
            try {
                chaves.registrar(chave, caminho, resposta.getStatus(), pedido.getRemoteAddr());
            } catch (RuntimeException e) {
                log.warn("Acesso à API não registrado: {}", e.getMessage());
            }
        }
    }

    private Contexto.Local local(int empresa) {
        if (empresa == Contexto.EMPRESA_PRINCIPAL) {
            return new Contexto.Local(empresa, null);
        }
        return new Contexto.Local(empresa, empresas.buscar(empresa).orElseThrow().esquema());
    }

    static void escrever(HttpServletResponse resposta, int status, String mensagem) throws IOException {
        resposta.setStatus(status);
        resposta.setContentType("application/json");
        resposta.setCharacterEncoding("UTF-8");
        resposta.getWriter().write("{\"message\":\"" + mensagem + "\"}");
    }
}
