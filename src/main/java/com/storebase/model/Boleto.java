package com.storebase.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Boleto simulado: um por parcela a receber. Nao existe banco por tras e o codigo de barras e invalido. */
public final class Boleto {

    private Boleto() {
    }

    /** Como o boleto esta, do mais recente para o mais antigo dos acontecimentos. */
    public enum Situacao { EMITIDO, VENCIDO, PAGO, ESTORNADO, CANCELADO, ENCERRADO }

    /**
     * @param descontoAte o desconto vale para pagamento ate este dia; nulo sem desconto
     * @param multaHoje   quanto de multa, juros e desconto um pagamento feito hoje teria
     * @param aPagar      o que um pagamento feito hoje custaria; zero no boleto que nao vale mais
     * @param remessaId   a remessa em que foi enviado ao banco simulado
     */
    public record Titulo(int id, long nossoNumero, int contaReceberId, int contaBancariaId, String conta,
                         int clienteId, String cliente, String documento, String endereco, String descricao,
                         BigDecimal valor, LocalDate vencimento, BigDecimal multa, BigDecimal jurosMes,
                         BigDecimal desconto, LocalDate descontoAte, String instrucoes, LocalDate emitidoEm,
                         LocalDate pagoEm, Integer remessaId, Situacao situacao, BigDecimal multaHoje,
                         BigDecimal jurosHoje, BigDecimal descontoHoje, BigDecimal aPagar, String codigoBarras,
                         String linhaDigitavel) {

        public boolean aberto() {
            return situacao == Situacao.EMITIDO || situacao == Situacao.VENCIDO;
        }
    }

    /**
     * @param multa      percentual sobre o valor, cobrado uma vez depois do vencimento
     * @param jurosMes   percentual ao mes, contado por dia de atraso
     * @param desconto   percentual para quem paga ate {@code descontoDias} antes do vencimento
     */
    public record Configuracao(BigDecimal multa, BigDecimal jurosMes, BigDecimal desconto, Integer descontoDias,
                               String instrucoes) {
    }

    /** @param condicoes nulas, valem as das Configuracoes de boleto */
    public record Emissao(List<Integer> contasReceber, Integer contaBancariaId, Configuracao condicoes) {
    }

    /** Baixa feita a mao. Juros (com a multa) e desconto nulos usam o calculado para hoje. */
    public record Recebimento(BigDecimal juros, BigDecimal desconto, Integer contaBancariaId) {
    }
}
