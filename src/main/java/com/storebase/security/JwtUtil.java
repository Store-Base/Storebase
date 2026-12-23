package com.storebase.security;

import com.storebase.model.Funcionario;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.util.Date;

/**
 * Geracao e validacao dos tokens JWT usados na autenticacao.
 * O segredo e a validade vem de configuracao (jwt.secret / jwt.expiration-ms),
 * nunca ficam no codigo.
 */
@Component
public class JwtUtil {

    static final String VERSAO_SESSAO = "versao";

    @Value("${jwt.secret}")
    private String secret;

    @Value("${jwt.expiration-ms}")
    private long expirationMs;

    private SecretKey key;

    @PostConstruct
    public void init() {
        this.key = Keys.hmacShaKeyFor(secret.getBytes());
    }

    /** A versao da sessao vai no token: quando ela muda no cadastro, o token deixa de valer. */
    public String gerarToken(Funcionario funcionario) {
        return Jwts.builder()
                .subject(String.valueOf(funcionario.getId()))
                .claim("login", funcionario.getLogin())
                .claim("cargo", funcionario.getCargo())
                .claim(VERSAO_SESSAO, funcionario.getVersaoSessao())
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + expirationMs))
                .signWith(key, Jwts.SIG.HS256)
                .compact();
    }

    public Claims validarEExtrairClaims(String token) {
        return Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }
}
