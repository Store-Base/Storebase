package com.storebase.util;

/**
 * Empresa em que a chamada atual trabalha. O JwtAuthenticationFilter define no comeco e limpa no fim. Fora de uma
 * chamada, como ao subir o servidor, vale a empresa principal.
 */
public final class Contexto {

    public static final int EMPRESA_PRINCIPAL = 1;

    /** @param esquema onde ficam as tabelas da empresa; nulo, o padrao do banco (a empresa principal) */
    public record Local(int empresaId, String esquema) {
    }

    private static final Local PADRAO = new Local(EMPRESA_PRINCIPAL, null);
    private static final ThreadLocal<Local> ATUAL = new ThreadLocal<>();

    private Contexto() {}

    public static Local atual() {
        Local local = ATUAL.get();
        return local == null ? PADRAO : local;
    }

    public static int empresa() {
        return atual().empresaId();
    }

    public static void usar(Local local) {
        ATUAL.set(local);
    }

    public static void limpar() {
        ATUAL.remove();
    }
}
