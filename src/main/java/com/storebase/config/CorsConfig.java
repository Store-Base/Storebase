package com.storebase.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.Arrays;

@Configuration
public class CorsConfig implements WebMvcConfigurer {

    private static final String[] ORIGENS_PADRAO = {
            "http://localhost:5173",
            "http://127.0.0.1:5500"
    };

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/**")
                .allowedOrigins(origensPermitidas())
                .allowedMethods("GET", "POST", "PUT", "DELETE", "PATCH", "OPTIONS")
                .allowedHeaders("*");
    }

    private String[] origensPermitidas() {
        String origens = System.getenv("CORS_ORIGINS");
        if (origens == null || origens.isBlank()) {
            return ORIGENS_PADRAO;
        }
        return Arrays.stream(origens.split(","))
                .map(String::trim)
                .toArray(String[]::new);
    }
}
