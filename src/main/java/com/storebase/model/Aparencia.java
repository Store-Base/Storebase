package com.storebase.model;

/**
 * Como o sistema aparece em uma empresa, para se saber na hora em qual se esta.
 *
 * @param cor  cor do menu e dos botoes, como #1e3a5f; nula, a padrao
 * @param tema paleta pronta da empresa; nula, a padrao
 * @param logo imagem PNG ou JPEG em data URL, no alto do menu; nula, o nome StoreBase
 */
public record Aparencia(String cor, String logo, String tema) {

    public static final Aparencia PADRAO = new Aparencia(null, null, null);
}
