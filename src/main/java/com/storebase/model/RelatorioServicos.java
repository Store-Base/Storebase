package com.storebase.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * A mao de obra do periodo, separada das pecas, que ja estao nas vendas. A receita e a da conta a receber, a mesma que
 * o DRE conta; a nota sem conta entra so no ISS das notas, para nada contar duas vezes.
 */
public record RelatorioServicos(List<Linha> linhas, BigDecimal receita, BigDecimal issDasNotas,
                                BigDecimal issPrevisto, int semAliquota) {

    /**
     * @param ordemId    nulo na NFS-e manual
     * @param receita    falso na nota manual que nao gerou conta a receber
     * @param notas      numeros das NFS-e, ou nulo quando ainda nao ha nota
     * @param iss        o das notas ou, sem nota, o previsto pelas aliquotas; nulo sem aliquota
     */
    public record Linha(LocalDate data, Integer ordemId, String cliente, String descricao, BigDecimal valor,
                        boolean receita, String notas, BigDecimal iss) {
    }
}
