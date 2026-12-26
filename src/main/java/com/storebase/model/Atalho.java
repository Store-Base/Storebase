package com.storebase.model;

/**
 * Tecla de uma acao do sistema.
 *
 * @param acao   o que a tecla faz
 * @param tecla  a que vale agora, como "F2", "Ctrl+K" ou "Alt+R"
 * @param padrao a que vem no sistema
 */
public record Atalho(Acao acao, String tecla, String padrao) {

    public enum Acao {
        CONSULTA_PRECO("F4"),
        BUSCA_GERAL("Ctrl+K"),
        CALCULADORA("Alt+K"),
        VENDA_FINALIZAR("F2"),
        VENDA_ESPERA("F8"),
        PDV_BUSCAR("F3"),
        PDV_QUANTIDADE("F7"),
        PDV_DESCONTO("F9"),
        PDV_CLIENTE("F10"),
        PDV_REMOVER_ITEM("Alt+R"),
        PDV_CANCELAR_VENDA("Alt+C"),
        PDV_RETOMAR("Alt+G");

        private final String padrao;

        Acao(String padrao) {
            this.padrao = padrao;
        }

        public String padrao() { return padrao; }
    }
}
