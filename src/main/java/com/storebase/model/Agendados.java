package com.storebase.model;

import com.storebase.security.Tela;

import java.time.LocalDate;
import java.util.List;

/** O que o sistema grava sozinho numa pasta: relatorios agendados e o pacote do contador. */
public final class Agendados {

    private Agendados() {}

    public enum Formato { PDF, PLANILHA }

    public enum Frequencia { DIARIO, SEMANAL, MENSAL }

    /** @param periodo falso nas fotos do momento, como o estoque baixo */
    public enum TipoRelatorio {
        VENDAS("Vendas", Tela.RELATORIO_VENDAS, true),
        ITENS_VENDIDOS("Itens vendidos", Tela.RELATORIO_VENDAS, true),
        RECEBIMENTOS("Recebimentos", Tela.CONTAS_RECEBER, true),
        PAGAMENTOS("Pagamentos", Tela.CONTAS_PAGAR, true),
        DESPESAS("Despesas", Tela.CONTAS_PAGAR, true),
        CONTAS_A_PAGAR("Contas a pagar em aberto", Tela.CONTAS_PAGAR, false),
        CONTAS_A_RECEBER("Contas a receber em aberto", Tela.CONTAS_RECEBER, false),
        ESTOQUE_BAIXO("Estoque baixo", Tela.ESTOQUE, false);

        private final String titulo;
        private final Tela tela;
        private final boolean periodo;

        TipoRelatorio(String titulo, Tela tela, boolean periodo) {
            this.titulo = titulo;
            this.tela = tela;
            this.periodo = periodo;
        }

        public String titulo() { return titulo; }
        public Tela tela() { return tela; }
        public boolean periodo() { return periodo; }
    }

    /**
     * @param dia         no semanal, 1 (segunda) a 7; no mensal, 1 a 28
     * @param nomes       inclui nomes de clientes
     * @param ultimoEnvio o ultimo dia marcado que ja foi atendido
     */
    public record Relatorio(int id, String nome, TipoRelatorio relatorio, Formato formato, String pasta,
                            Frequencia frequencia, int dia, int hora, boolean nomes, boolean ligado,
                            LocalDate ultimoEnvio, String ultimoArquivo, String ultimoErro) {
    }

    public record Opcao(TipoRelatorio relatorio, String titulo) {
    }

    /** @param administrador so ele escolhe pasta: quem grava e o servidor */
    public record Painel(List<Relatorio> relatorios, List<Opcao> opcoes, boolean administrador) {
    }

    /** @param dia a partir de que dia do mes o pacote do mes anterior sai */
    public record PastaContador(boolean ligado, String pasta, int dia, boolean nomes, boolean xml, String ultimoMes,
                                String ultimoArquivo, String ultimoErro) {
    }
}
