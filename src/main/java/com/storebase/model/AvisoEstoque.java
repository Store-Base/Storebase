package com.storebase.model;

import java.time.LocalDate;

/**
 * Resumo diario dos produtos em estoque critico, por e-mail.
 *
 * @param destinatarios enderecos separados por virgula
 * @param hora          a partir de que hora do dia envia, de 0 a 23
 * @param ultimoEnvio   nulo enquanto nenhum resumo saiu
 * @param ultimoErro    por que a ultima tentativa falhou; nulo depois que uma da certo
 */
public record AvisoEstoque(boolean ligado, String destinatarios, int hora, LocalDate ultimoEnvio, String ultimoErro) {

    public static final AvisoEstoque PADRAO = new AvisoEstoque(false, "", 8, null, null);

    /** O que a tela mostra. */
    public record Situacao(AvisoEstoque aviso, boolean servidorConfigurado) {
    }

    /** O que a tela envia. */
    public record Entrada(boolean ligado, String destinatarios, Integer hora) {
    }
}
