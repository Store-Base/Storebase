package com.storebase.api;

import com.storebase.repository.EmpresaRepository;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/** As rotas /api/v1 so aceitam chave de API, so consultam, e a chave nao abre nenhuma outra rota. */
@Configuration
public class ApiSecurityConfig {

    @Bean
    @Order(1)
    public SecurityFilterChain filtroDaApi(HttpSecurity http, ChaveApiService chaves, EmpresaRepository empresas)
            throws Exception {
        http
            .securityMatcher("/api/v1/**")
            .csrf(csrf -> csrf.disable())
            .sessionManagement(sessao -> sessao.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(regras -> regras
                .requestMatchers(HttpMethod.GET, "/api/v1/**").authenticated()
                .anyRequest().denyAll())
            .exceptionHandling(erros -> erros
                .authenticationEntryPoint((pedido, resposta, e) -> ChaveApiFilter.escrever(resposta, 401,
                        "Chave de API ausente, inválida ou cancelada."))
                .accessDeniedHandler((pedido, resposta, e) -> ChaveApiFilter.escrever(resposta, 403,
                        "A API só consulta, e a chave não tem permissão para isto.")))
            .addFilterBefore(new ChaveApiFilter(chaves, empresas), UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }
}
