package com.storebase.security;

import com.storebase.model.Funcionario;
import com.storebase.repository.FuncionarioRepository;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.dao.DataAccessException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerExceptionResolver;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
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
    @Qualifier("handlerExceptionResolver")
    private HandlerExceptionResolver tratadorDeErros;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {

        String header = request.getHeader("Authorization");

        if (header != null && header.startsWith("Bearer ")) {
            try {
                buscarDono(header.substring(7)).ifPresent(funcionario ->
                        SecurityContextHolder.getContext().setAuthentication(
                                new UsernamePasswordAuthenticationToken(
                                        String.valueOf(funcionario.getId()), null, papeis(funcionario))));
            } catch (DataAccessException e) {
                // Banco fora do ar nao e token invalido: um 401 aqui deslogaria todo mundo.
                tratadorDeErros.resolveException(request, response, null, e);
                return;
            }
        }

        filterChain.doFilter(request, response);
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
            return List.of();
        }
        List<GrantedAuthority> papeis = new ArrayList<>();
        papeis.add(new SimpleGrantedAuthority("ROLE_" + funcionario.getCargo()));
        funcionario.getTelas().forEach(tela -> papeis.add(new SimpleGrantedAuthority(tela.autoridade())));
        return papeis;
    }
}
