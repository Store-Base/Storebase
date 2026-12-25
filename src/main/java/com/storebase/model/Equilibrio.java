package com.storebase.model;

import java.math.BigDecimal;
import java.util.List;

/** Quanto a empresa precisa vender no mes para pagar os custos. */
public final class Equilibrio {

    private Equilibrio() {
    }

    /**
     * @param mesDaMargem  de onde saiu a margem: o proprio mes, ou os tres anteriores quando ainda nao houve venda
     * @param margem       quanto de cada R$ 100 vendidos sobra para os custos fixos; nulo sem venda nenhuma
     * @param pontoMensal  nulo quando nao ha margem ou ela e negativa
     * @param faltaPorDia  o que falta, dividido pelos dias de venda que restam; nulo fora do mes atual
     * @param aviso        por que nao ha calculo, ou o que o torna fraco
     */
    public record Resultado(String mes, String mesDaMargem, BigDecimal receita, BigDecimal variaveis,
                            BigDecimal fixos, BigDecimal margem, BigDecimal pontoMensal, BigDecimal pontoDiario,
                            int diasDeVenda, BigDecimal falta, BigDecimal faltaPorDia, String aviso) {
    }

    /**
     * @param escolhido  nulo: vale o automatico
     * @param automatico o que o sistema usa sem escolha; DEDUCAO desconta da receita
     */
    public record Tipo(int id, int codigo, String nome, String escolhido, String automatico) {
    }

    public record Configuracao(Integer diasDeVenda, List<Tipo> tipos) {
    }
}
