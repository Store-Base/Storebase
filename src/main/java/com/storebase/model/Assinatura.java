package com.storebase.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Modulo de assinaturas (N296 a N305): planos, adesao, cobranca automatica em Contas a receber e DRE, uso por ciclo,
 * troca de plano, pausa, inadimplencia, cancelamento, caixa do mes (baixa estoque) e painel.
 */
public final class Assinatura {

    private Assinatura() {}

    public enum Periodicidade {
        MENSAL(1),
        BIMESTRAL(2),
        TRIMESTRAL(3),
        SEMESTRAL(6),
        ANUAL(12);

        private final int meses;

        Periodicidade(int meses) {
            this.meses = meses;
        }

        public int meses() {
            return meses;
        }

        /** Valor equivalente por mes, para o MRR do painel. */
        public BigDecimal equivalenteMensal(BigDecimal valor) {
            if (valor == null) {
                return BigDecimal.ZERO;
            }
            return valor.divide(BigDecimal.valueOf(meses), 2, RoundingMode.HALF_UP);
        }
    }

    public enum TipoMulta {
        PERCENTUAL,
        FIXO
    }

    public enum Situacao {
        ATIVA,
        PAUSADA,
        INADIMPLENTE,
        CANCELADA
    }

    public enum TipoEvento {
        ADESAO,
        COBRANCA,
        USO,
        TROCA_PLANO,
        PAUSA,
        RETOMADA,
        INADIMPLENCIA,
        REGULARIZACAO,
        CANCELAMENTO,
        CAIXA_ENTREGUE,
        CAIXA_ESTORNADA
    }

    public enum SituacaoEntrega {
        PENDENTE,
        ENTREGUE,
        CANCELADA
    }

    /** Produto que entra na caixa do mes (no plano ou em uma entrega especifica). */
    public record ItemCaixa(int produtoId, String produto, String unidade, BigDecimal quantidade, BigDecimal estoqueAtual) {
    }

    public record ItemCaixaEntrada(Integer produtoId, BigDecimal quantidade) {
    }

    public record Plano(int id, String nome, String descricao, BigDecimal valor, Periodicidade periodicidade,
                        Integer limiteUsos, int diasTolerancia, Integer fidelidadeMeses,
                        BigDecimal multaCancelamento, TipoMulta multaTipo, Integer planoContaId,
                        String planoConta, boolean incluiCaixa, boolean ativo, int assinaturasAtivas,
                        List<ItemCaixa> itensCaixa) {
    }

    public record PlanoEntrada(String nome, String descricao, BigDecimal valor, Periodicidade periodicidade,
                               Integer limiteUsos, Integer diasTolerancia, Integer fidelidadeMeses,
                               BigDecimal multaCancelamento, TipoMulta multaTipo, Integer planoContaId,
                               Boolean incluiCaixa, Boolean ativo, List<ItemCaixaEntrada> itensCaixa) {
    }

    public record Resumo(int id, int clienteId, String cliente, String celularCliente, boolean aceitaMensagens,
                         int planoId, String plano, Situacao situacao, BigDecimal valor,
                         Periodicidade periodicidade, int diaVencimento, LocalDate inicio, LocalDate proximaCobranca,
                         String formaPagamento, String observacao, LocalDate pausadaEm, LocalDate retornoPrevisto,
                         String motivoPausa, LocalDate canceladaEm, String motivoCancelamento,
                         BigDecimal multaCancelamento, Integer limiteUsos, int usosNoCiclo, boolean incluiCaixa,
                         int cobrancasVencidas, BigDecimal valorVencido, int diasAtraso) {
    }

    public record Evento(long id, TipoEvento tipo, String descricao, String funcionario, LocalDateTime criadoEm) {
    }

    public record Cobranca(int id, int assinaturaId, String competencia, int contaReceberId, BigDecimal valor,
                           BigDecimal valorPago, LocalDate vencimento, boolean paga, boolean vencida,
                           boolean cancelada) {
    }

    public record Uso(int id, int assinaturaId, String competencia, LocalDate data, int quantidade, String observacao,
                      String funcionario, LocalDateTime estornadoEm, LocalDateTime criadoEm) {
    }

    public record Detalhe(Resumo assinatura, List<Cobranca> cobrancas, List<Uso> usos, List<Evento> eventos) {
    }

    public record Adesao(Integer clienteId, Integer planoId, BigDecimal valor, Periodicidade periodicidade,
                         Integer diaVencimento, LocalDate inicio, String formaPagamento, String observacao,
                         Boolean gerarPrimeiraCobranca) {
    }

    public record TrocaPlano(Integer novoPlanoId, BigDecimal novoValor, Periodicidade novaPeriodicidade,
                             Boolean aplicarProximoCiclo, BigDecimal diferencaProporcional, String observacao) {
    }

    public record Pausa(LocalDate retornoPrevisto, String motivo) {
    }

    public record Cancelamento(String motivo, Boolean cancelarCobrancasAbertas, BigDecimal multa,
                               LocalDate vencimentoMulta) {
    }

    public record NovoUso(LocalDate data, Integer quantidade, String observacao) {
    }

    public record Entrega(int id, int assinaturaId, int clienteId, String cliente, int planoId, String plano,
                          String competencia, SituacaoEntrega situacao, LocalDateTime entregueEm,
                          String observacao, String funcionario, List<ItemCaixa> itens) {
    }

    public record EntregaItens(List<ItemCaixaEntrada> itens, String observacao) {
    }

    public record Inadimplente(int assinaturaId, int clienteId, String cliente, String celular, boolean aceitaMensagens,
                               String plano, Situacao situacao, int parcelasVencidas, BigDecimal valorVencido,
                               LocalDate primeiroVencimento, int diasAtraso, int diasTolerancia) {
    }

    public record ResumoPlano(int planoId, String nome, int ativas, BigDecimal receitaMensal) {
    }

    public record MesPainel(String mes, int adesoes, int cancelamentos, BigDecimal faturado) {
    }

    public record RenovacaoProxima(int assinaturaId, String cliente, String plano, LocalDate data, BigDecimal valor) {
    }

    public record Painel(BigDecimal receitaMensalRecorrente, int ativas, int pausadas, int inadimplentes,
                         int canceladasNoMes, BigDecimal taxaCancelamentoMes, BigDecimal valorEmAberto,
                         BigDecimal valorVencido, int entregasPendentesMes, List<ResumoPlano> porPlano,
                         List<MesPainel> ultimosMeses, List<RenovacaoProxima> proximasRenovacoes) {
    }
}
