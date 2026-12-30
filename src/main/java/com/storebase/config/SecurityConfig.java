package com.storebase.config;

import com.storebase.security.JwtAuthenticationFilter;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.util.Map;

/**
 * Autorizacao real por perfil (P0.3). Substitui a SecurityConfig provisoria de
 * P0.2 que liberava tudo. Toda rota exige token valido, exceto o login, o
 * preflight de CORS e a consulta pública por segredo de rastreamento. O papel por endpoint fica em cada controller via @PreAuthorize.
 */
@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    @Autowired
    private JwtAuthenticationFilter jwtAuthenticationFilter;

    @Autowired
    private ObjectMapper objectMapper;

    @Bean
    @Order(2) // depois da cadeia da API (/api/v1), que so aceita chave
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            .csrf(csrf -> csrf.disable())
            // Usa as origens da CorsConfig. Precisa estar aqui para o 401 e o 403
            // tambem levarem os cabecalhos de CORS; sem eles o navegador os esconde.
            .cors(Customizer.withDefaults())
            .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll() // preflight de CORS
                .requestMatchers("/funcionarios/autenticar").permitAll()
                .requestMatchers(HttpMethod.POST, "/rastreamento-publico/consultar").permitAll()
                .requestMatchers(
                        "/swagger-ui/**", "/swagger-ui.html", "/v3/api-docs/**"
                ).permitAll()
                // Quem ainda precisa trocar a senha entra sem papel nenhum: so chega aqui.
                .requestMatchers(HttpMethod.PUT, "/funcionarios/minha-senha").authenticated()
                .anyRequest().hasAnyRole("ADMINISTRADOR", "VENDEDOR", "GERENTE_ESTOQUE")
            )
            .exceptionHandling(ex -> ex
                // Sem token / token invalido -> 401 (o frontend faz logout).
                // Token valido mas papel errado -> 403.
                // Nao usar sendError: ele reencaminha para /error, que exige token,
                // e o 403 chegaria ao front como 401.
                .authenticationEntryPoint((req, res, e) ->
                        escreverErro(res, HttpServletResponse.SC_UNAUTHORIZED,
                                "Sessão inválida ou expirada. Faça login novamente."))
                .accessDeniedHandler((req, res, e) ->
                        escreverErro(res, HttpServletResponse.SC_FORBIDDEN,
                                "Você não tem permissão para acessar este recurso."))
            )
            .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    private void escreverErro(HttpServletResponse res, int status, String mensagem) throws IOException {
        res.setStatus(status);
        res.setContentType(MediaType.APPLICATION_JSON_VALUE);
        res.setCharacterEncoding("UTF-8");
        objectMapper.writeValue(res.getWriter(), Map.of("message", mensagem));
    }
}
