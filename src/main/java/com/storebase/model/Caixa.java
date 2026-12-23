package com.storebase.model;

import java.math.BigDecimal;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.storebase.util.Dinheiro;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Um caixa, da abertura ao fechamento. So o dinheiro entra na contagem; as outras formas aparecem para conferir.
 *
 * @param valorEsperado dinheiro que deveria estar na gaveta; com o caixa aberto, o de agora
 * @param valorContado  nulo com o caixa aberto
 * @param reforcos      dinheiro colocado na gaveta fora das vendas
 * @param devolucoes    dinheiro que voltou para clientes, em devolucoes e cancelamentos
 * @param recebimentos  dinheiro de baixas de contas a receber
 * @param pagamentos    dinheiro de baixas de contas a pagar
 * @param movimentos    nulo nas listas
 */
public record Caixa(int id, LocalDateTime abertoEm, String abertoPor, BigDecimal valorAbertura, LocalDateTime fechadoEm,
                    String fechadoPor, BigDecimal valorEsperado, BigDecimal valorContado, String observacao,
                    BigDecimal vendasDinheiro, BigDecimal reforcos, BigDecimal retiradas, BigDecimal devolucoes,
                    BigDecimal recebimentos, BigDecimal pagamentos, List<Forma> formas, List<Movimento> movimentos) {

    public enum Tipo { VENDA, CANCELAMENTO, DEVOLUCAO, REFORCO, RETIRADA, RECEBIMENTO, PAGAMENTO }

    /** Negativa quando faltou dinheiro. Nula com o caixa aberto. */
    @JsonProperty
    public BigDecimal diferenca() {
        return valorContado == null ? null : Dinheiro.arredondar(valorContado.subtract(valorEsperado));
    }

    /** Vendas e devolucoes de uma forma de pagamento. Reforco e retirada ficam de fora. */
    public record Forma(String forma, BigDecimal vendas, BigDecimal devolucoes, BigDecimal recebimentos,
                        BigDecimal pagamentos, BigDecimal total) {
    }

    /** @param valor positivo quando entra e negativo quando sai */
    public record Movimento(long id, LocalDateTime data, Tipo tipo, String formaPagamento, BigDecimal valor,
                            Integer vendaId, Integer devolucaoId, String funcionario, String motivo) {
    }

    /** Os caixas abertos no periodo. A diferenca soma so os que ja fecharam. */
    public record Relatorio(List<Caixa> caixas, Totais totais) {
    }

    public record Totais(BigDecimal vendasDinheiro, BigDecimal reforcos, BigDecimal retiradas, BigDecimal devolucoes,
                         BigDecimal recebimentos, BigDecimal pagamentos, BigDecimal diferenca, List<Forma> formas) {
    }
}
