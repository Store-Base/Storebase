package com.storebase.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.security.SignatureException;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** T11 / CT14: geracao, leitura e recusa do token. */
class JwtUtilTest {

    private static final String SEGREDO = "segredo-usado-somente-nos-testes-0123456789";
    private static final long OITO_HORAS = Duration.ofHours(8).toMillis();

    @Test
    void tokenGeradoTrazIdLoginECargo() {
        JwtUtil jwt = jwtUtil(SEGREDO, OITO_HORAS);

        Claims claims = jwt.validarEExtrairClaims(jwt.gerarToken(7, "leo.admin", "ADMINISTRADOR"));

        assertEquals("7", claims.getSubject());
        assertEquals("leo.admin", claims.get("login", String.class));
        assertEquals("ADMINISTRADOR", claims.get("cargo", String.class));
    }

    @Test
    void tokenVenceDepoisDoPrazoConfigurado() {
        JwtUtil jwt = jwtUtil(SEGREDO, OITO_HORAS);

        Claims claims = jwt.validarEExtrairClaims(jwt.gerarToken(7, "leo.admin", "ADMINISTRADOR"));

        long prazo = claims.getExpiration().getTime() - claims.getIssuedAt().getTime();
        assertEquals(OITO_HORAS, prazo, 1000); // o JWT guarda as datas em segundos
    }

    @Test
    void tokenVencidoERecusado() {
        JwtUtil jwt = jwtUtil(SEGREDO, -60_000);
        String vencido = jwt.gerarToken(7, "leo.admin", "ADMINISTRADOR");

        assertThrows(ExpiredJwtException.class, () -> jwt.validarEExtrairClaims(vencido));
    }

    @Test
    void tokenAssinadoComOutraChaveERecusado() {
        String forjado = jwtUtil("outra-chave-que-o-servidor-nao-conhece-9876543210", OITO_HORAS)
                .gerarToken(7, "leo.admin", "ADMINISTRADOR");

        assertThrows(SignatureException.class,
                () -> jwtUtil(SEGREDO, OITO_HORAS).validarEExtrairClaims(forjado));
    }

    private static JwtUtil jwtUtil(String segredo, long validadeMs) {
        JwtUtil jwt = new JwtUtil();
        ReflectionTestUtils.setField(jwt, "secret", segredo);
        ReflectionTestUtils.setField(jwt, "expirationMs", validadeMs);
        jwt.init();
        return jwt;
    }
}
