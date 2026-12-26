package com.storebase.model;

import java.math.BigDecimal;

/** Retencao na fonte nas notas de servico: as regras e o que cada nota reteve. Simulada. */
public final class Retencao {

    private Retencao() {}

    /**
     * Percentuais que o tomador desconta do pagamento.
     *
     * @param servicoId      nulo vale para qualquer servico
     * @param clienteId      nulo vale para qualquer cliente
     * @param iss            o ISS da nota e retido pelo tomador
     * @param dispensaMinima nao retem quando o IRRF, ou a soma de CSLL, PIS e Cofins, da ate R$ 10,00
     */
    public record Regra(int id, String nome, Integer servicoId, String servico, Integer clienteId, String cliente,
                        BigDecimal irrf, BigDecimal csll, BigDecimal pis, BigDecimal cofins, BigDecimal inss,
                        boolean iss, boolean dispensaMinima, boolean ativo) {
    }

    /** O que uma nota reteve, em reais. */
    public record Retido(BigDecimal irrf, BigDecimal csll, BigDecimal pis, BigDecimal cofins, BigDecimal inss,
                         BigDecimal iss) {

        public static final Retido NADA = new Retido(BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);

        public BigDecimal total() {
            return irrf.add(csll).add(pis).add(cofins).add(inss).add(iss);
        }
    }
}
