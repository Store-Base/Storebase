package com.storebase.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** O que trava uma acao ate alguem liberar. */
public final class Bloqueio {

    private Bloqueio() {}

    public enum Tipo {
        ABAIXO_CUSTO("Pedido de venda abaixo do custo"),
        INADIMPLENCIA("Cliente com conta vencida"),
        LIMITE_CANCELAMENTOS("Limite de cancelamentos do dia"),
        LIMITE_DESCONTO("Limite de desconto do dia"),
        LIMITE_SANGRIA("Limite de sangria do dia"),
        LIMITE_GRUPO("Limite do grupo de clientes"),
        APROVACAO_CONTA("Conta a pagar para aprovar");

        private final String nome;

        Tipo(String nome) {
            this.nome = nome;
        }

        public String nome() { return nome; }
    }

    public enum ModoCusto { DESLIGADO, AVISAR, BLOQUEAR }

    public enum Situacao { BLOQUEADA, PENDENTE, APROVADA, NEGADA, USADA }

    /**
     * Os limites sao por funcionario e por dia; nulo, sem limite.
     *
     * @param avisoPercentual a partir de quanto do limite a pessoa aparece nos alertas
     * @param vezesNormal     quantas vezes a media dela nos ultimos 30 dias vira alerta
     */
    public record Configuracao(ModoCusto abaixoCusto, boolean liquidacaoLivre, boolean inadimplencia,
                               int toleranciaDias, BigDecimal valorMinimo, Integer limiteCancelamentos,
                               BigDecimal limiteDesconto, BigDecimal limiteSangria, int avisoPercentual,
                               BigDecimal vezesNormal, boolean avisoTelegram) {

        public static final Configuracao PADRAO = new Configuracao(ModoCusto.AVISAR, true, true, 5, BigDecimal.ZERO,
                null, null, null, 80, new BigDecimal("2.0"), false);
    }

    public record Limite(int funcionarioId, String nome, Integer cancelamentos, BigDecimal desconto,
                         BigDecimal sangria) {
    }

    public record Excecao(int clienteId, String nome, String motivo) {
    }

    /** O quanto uma pessoa cancelou, deu de desconto e retirou do caixa. */
    public record Uso(int cancelamentos, BigDecimal desconto, BigDecimal sangria) {
    }

    public record UsoDeAlguem(int funcionarioId, String nome, Uso uso) {
    }

    public enum Nivel { PERTO, NO_LIMITE, FORA_DO_NORMAL }

    public record Alerta(String funcionario, String assunto, Nivel nivel, BigDecimal hoje, BigDecimal limite,
                         BigDecimal normal, boolean dinheiro) {
    }

    /** @param soAviso a propria pessoa confirma com o motivo, sem senha de ninguem */
    public record Liberacao(int id, Tipo tipo, int solicitanteId, String solicitante, LocalDateTime criadaEm,
                            String descricao, BigDecimal valor, boolean soAviso, Situacao situacao, String motivo,
                            String decididaPor, LocalDateTime decididaEm, String resposta) {
    }

    /** O que o aviso no alto da tela mostra. */
    public record Avisos(boolean podeLiberar, int pendentes, int alertas, List<Liberacao> minhas) {
    }
}
