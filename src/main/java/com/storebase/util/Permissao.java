package com.storebase.util;

import com.storebase.security.Tela;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

/** Para quando uma resposta tem partes de telas diferentes e cada uma so vai para quem tem a tela. */
public final class Permissao {

    private Permissao() {}

    public static boolean temAlguma(Tela... telas) {
        Authentication autenticacao = SecurityContextHolder.getContext().getAuthentication();
        if (autenticacao == null) {
            return false;
        }
        if (UsuarioAtual.ehAdministrador(autenticacao)) {
            return true;
        }
        for (Tela tela : telas) {
            if (autenticacao.getAuthorities().stream().map(GrantedAuthority::getAuthority)
                    .anyMatch(tela.autoridade()::equals)) {
                return true;
            }
        }
        return false;
    }

    public static boolean tem(Tela tela) {
        return temAlguma(tela);
    }

    public static boolean administrador() {
        Authentication autenticacao = SecurityContextHolder.getContext().getAuthentication();
        return autenticacao != null && UsuarioAtual.ehAdministrador(autenticacao);
    }

    /** Vira 403, como o PreAuthorize. */
    public static void exigir(Tela tela) {
        if (!tem(tela)) {
            throw new org.springframework.security.access.AccessDeniedException(
                    "Você não tem acesso à tela que esta opção usa.");
        }
    }
}
