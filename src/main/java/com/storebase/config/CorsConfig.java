package com.storebase.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.Arrays;
import java.util.List;

@Configuration
public class CorsConfig {

    private static final List<String> ORIGENS_PADRAO = List.of("http://localhost:5173");

    /** O Spring Security procura este bean pelo nome e aplica o CORS antes de conferir o token. */
    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration cors = new CorsConfiguration();
        cors.setAllowedOrigins(origensPermitidas());
        cors.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "PATCH", "OPTIONS"));
        cors.setAllowedHeaders(List.of("*"));
        cors.setExposedHeaders(List.of("X-Desfazer"));
        cors.setMaxAge(1800L);
        UrlBasedCorsConfigurationSource origem = new UrlBasedCorsConfigurationSource();
        origem.registerCorsConfiguration("/**", cors);
        return origem;
    }

    private List<String> origensPermitidas() {
        String origens = System.getenv("CORS_ORIGINS");
        if (origens == null || origens.isBlank()) {
            return ORIGENS_PADRAO;
        }
        return Arrays.stream(origens.split(","))
                .map(String::trim)
                .toList();
    }
}
