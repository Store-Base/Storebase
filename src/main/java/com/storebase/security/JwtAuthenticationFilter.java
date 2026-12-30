package com.storebase.security;

import com.storebase.model.Funcionario;
import com.storebase.repository.AcessoTemporarioRepository;
import com.storebase.repository.FuncionarioRepository;
import com.storebase.service.EmpresaService;
import com.storebase.util.Contexto;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.dao.DataAccessException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerExceptionResolver;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Le o header Authorization: Bearer <jwt>, valida o token e confere no cadastro se
 * a pessoa continua ativa, com a mesma senha e o mesmo cargo. So entao popula o
 * SecurityContext com o id do funcionario, o papel (ROLE_<cargo>) e as telas liberadas (TELA_<tela>). Sem isso segue
 * sem autenticar: a SecurityConfig decide se a rota exige autenticacao.
 */
@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    @Autowired
    private JwtUtil jwtUtil;

    @Autowired
    private FuncionarioRepository funcionarioRepository;

    @Autowired
    private EmpresaService empresaService;

    @Autowired
    private AcessoTemporarioRepository acessoTemporarioRepository;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    @Qualifier("handlerExceptionResolver")
    private HandlerExceptionResolver tratadorDeErros;

    /** A API /api/v1 tem a entrada dela, por chave: este filtro apagaria a empresa que ela escolheu. */
    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String caminho = request.getRequestURI().substring(request.getContextPath().length());
        return caminho.equals("/api/v1") || caminho.startsWith("/api/v1/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {

        String header = request.getHeader("Authorization");
        boolean acompanhamentoPublico = "POST".equals(request.getMethod())
                && request.getRequestURI().substring(request.getContextPath().length()).equals("/rastreamento-publico/consultar");

        Contexto.limpar();
        try {
            if (!acompanhamentoPublico && header != null && header.startsWith("Bearer ")) {
                try {
                    Optional<Funcionario> dono = buscarDono(header.substring(7));
                    if (dono.isPresent()) {
                        entrar(dono.get(), request);
                    }
                } catch (DataAccessException e) {
                    // Banco fora do ar nao e token invalido: um 401 aqui deslogaria todo mundo.
                    tratadorDeErros.resolveException(request, response, null, e);
                    return;
                } catch (AccessDeniedException e) {
                    recusar(response, e.getMessage());
                    return;
                }
            }
            filterChain.doFilter(request, response);
        } finally {
            Contexto.limpar();
        }
    }

    private void entrar(Funcionario funcionario, HttpServletRequest request) {
        // Quem ainda vai trocar a senha nao trabalha em empresa nenhuma.
        if (!funcionario.isTrocarSenha()) {
            Contexto.usar(empresaService.localDe(funcionario, request.getHeader("X-Empresa")));
        }
        List<GrantedAuthority> papeis = papeis(funcionario);
        // As telas emprestadas sao lidas a cada chamada: passou do tempo, a proxima ja e recusada.
        if (!funcionario.isTrocarSenha()) {
            acessoTemporarioRepository.valendo(funcionario.getId()).forEach(meu ->
                    papeis.add(new SimpleGrantedAuthority(meu.tela().autoridade())));
        }
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                String.valueOf(funcionario.getId()), null, papeis));
    }

    /** O CorsFilter roda antes deste, entao o navegador ainda consegue ler a mensagem. */
    private void recusar(HttpServletResponse response, String mensagem) throws IOException {
        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        objectMapper.writeValue(response.getWriter(), Map.of("message", mensagem));
    }

    private Optional<Funcionario> buscarDono(String token) {
        int id;
        Integer versao;
        try {
            Claims claims = jwtUtil.validarEExtrairClaims(token);
            id = Integer.parseInt(claims.getSubject());
            versao = claims.get(JwtUtil.VERSAO_SESSAO, Integer.class);
        } catch (JwtException | IllegalArgumentException e) {
            return Optional.empty(); // invalido ou expirado
        }
        // Os tokens de antes da v2.5 nao tem versao e pedem um login novo.
        return funcionarioRepository.buscarPorId(id)
                .filter(funcionario -> versao != null && versao == funcionario.getVersaoSessao());
    }

    private static List<GrantedAuthority> papeis(Funcionario funcionario) {
        if (funcionario.isTrocarSenha()) {
            return new ArrayList<>();
        }
        List<GrantedAuthority> papeis = new ArrayList<>();
        papeis.add(new SimpleGrantedAuthority("ROLE_" + funcionario.getCargo()));
        funcionario.getTelas().forEach(tela -> papeis.add(new SimpleGrantedAuthority(tela.autoridade())));
        return papeis;
    }
}
