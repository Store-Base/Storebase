package com.storebase.util;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/** Quem fez a chamada. O JwtAuthenticationFilter guarda o id do funcionario no nome da autenticacao. */
public final class UsuarioAtual {

    private UsuarioAtual() {}

    /** Nulo quando quem age e o proprio sistema, como ao subir o servidor. */
    public static Integer id() {
        Authentication autenticacao = SecurityContextHolder.getContext().getAuthentication();
        return autenticacao != null && autenticacao.getName().matches("\\d+")
                ? Integer.valueOf(autenticacao.getName()) : null;
    }

    public static boolean ehAdministrador(Authentication autenticacao) {
        return autenticacao.getAuthorities().stream()
                .anyMatch(autoridade -> "ROLE_ADMINISTRADOR".equals(autoridade.getAuthority()));
    }
}
