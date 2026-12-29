package com.storebase.model;

/**
 * Como cada pessoa quer ver o sistema. Vale em qualquer computador em que ela entrar.
 *
 * @param tema         claro, escuro ou sistema
 * @param paleta       as cores; nula, a da empresa
 * @param letra        normal, grande, maior ou enorme
 * @param folga        normal ou ampla: botoes e linhas mais espacados
 * @param calculadora  o botao da calculadora no alto
 * @param idioma       pt-BR, en ou es (por funcionario; fiscal permanece em portugues)
 */
public record Preferencias(String tema, String paleta, String letra, boolean contraste, String folga,
                           boolean semAnimacao, boolean sublinharLinks, boolean calculadora, String idioma) {

    public Preferencias {
        if (idioma == null || idioma.isBlank()) {
            idioma = "pt-BR";
        }
    }
}
