package com.storebase.model;

import com.storebase.security.Tela;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

/** Regras se/entao e tarefas que se repetem. */
public final class Automacao {

    private Automacao() {}

    /**
     * @param tela  quem a tem pode criar e ver a regra
     * @param usaDias  nome do campo de dias, ou nulo quando nao se aplica
     * @param usaValor nome do campo de valor, ou nulo
     */
    public enum Evento {
        ESTOQUE_BAIXO("Um produto fica abaixo do estoque mínimo", Tela.ESTOQUE, null, null),
        CONTA_PAGAR_VENCENDO("Uma conta a pagar está para vencer", Tela.CONTAS_PAGAR, "Quantos dias antes",
                "Só a partir de (R$)"),
        CONTA_RECEBER_ATRASADA("Uma conta a receber está atrasada", Tela.CONTAS_RECEBER, "Atrasada há pelo menos (dias)",
                "Só a partir de (R$)"),
        ORCAMENTO_PARADO("Um orçamento está parado", Tela.ORCAMENTOS, "Sem virar pedido de venda há (dias)",
                "Só a partir de (R$)"),
        OS_ATRASADA("Uma ordem de serviço passou da previsão", Tela.ORDENS_SERVICO, "Atrasada há pelo menos (dias)",
                null),
        ANIVERSARIO("Um cliente faz aniversário", Tela.CLIENTES, "Quantos dias antes", null),
        VENDA_GRANDE("Um pedido de venda grande é registrado", Tela.VENDAS, null, "A partir de (R$)");

        private final String titulo;
        private final Tela tela;
        private final String usaDias;
        private final String usaValor;

        Evento(String titulo, Tela tela, String usaDias, String usaValor) {
            this.titulo = titulo;
            this.tela = tela;
            this.usaDias = usaDias;
            this.usaValor = usaValor;
        }

        public String titulo() { return titulo; }
        public Tela tela() { return tela; }
        public String usaDias() { return usaDias; }
        public String usaValor() { return usaValor; }
    }

    /** Nada aqui vende, paga, exclui ou muda preco. */
    public enum Acao { AVISAR, TAREFA, PEDIDO_COMPRA }

    /** @param responsavelId quem recebe o aviso ou a tarefa; nulo no aviso, todos com acesso */
    public record Regra(int id, String nome, Evento evento, Acao acao, int dias, BigDecimal valor, String categoria,
                        Integer responsavelId, String responsavel, boolean ligada, LocalDateTime ligadaEm,
                        int criadaPor) {
    }

    public record Execucao(int id, String regra, String descricao, String resultado, boolean sucesso,
                           LocalDateTime quando) {
    }

    /** @param id do registro que casou com a regra */
    public record Achado(String chave, int id, String descricao) {
    }

    public record Modelo(String nome, Evento evento, Acao acao, int dias, BigDecimal valor) {
    }

    public record DescricaoEvento(Evento evento, String titulo, String usaDias, String usaValor) {
    }

    public record Painel(List<Regra> regras, List<DescricaoEvento> eventos, List<Modelo> modelos,
                        List<Agenda.Opcao> pessoas, List<String> categorias, List<Execucao> registro) {
    }

    public enum Periodo { DIARIA, SEMANAL, MENSAL, ANUAL }

    /**
     * @param inicio      primeiro dia; o dia da semana, do mes e do ano saem dele
     * @param antecedencia quantos dias antes a tarefa aparece
     * @param diaUtil     passa para o proximo dia util quando cai em fim de semana ou feriado
     */
    public record Repetida(int id, String titulo, String descricao, Integer responsavelId, String responsavel,
                           Periodo periodo, LocalDate inicio, LocalDate fim, LocalTime hora, int antecedencia,
                           boolean diaUtil, boolean ligada, LocalDate geradaAte, int criadaPor) {
    }
}
