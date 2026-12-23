package com.storebase.exception;

import java.time.Duration;

/** Login bloqueado por excesso de senhas erradas. */
public class MuitasTentativasException extends RuntimeException {

    private final transient Duration espera;

    public MuitasTentativasException(Duration espera) {
        super("Muitas tentativas seguidas. Tente de novo em " + emMinutos(espera) + ".");
        this.espera = espera;
    }

    public Duration getEspera() {
        return espera;
    }

    private static String emMinutos(Duration espera) {
        long minutos = Math.max(1, (espera.toSeconds() + 59) / 60);
        return minutos == 1 ? "1 minuto" : minutos + " minutos";
    }
}
