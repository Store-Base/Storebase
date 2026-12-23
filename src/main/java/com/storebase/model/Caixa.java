package com.storebase.model;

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
 * @param movimentos    nulo nas listas
 */
public record Caixa(int id, LocalDateTime abertoEm, String abertoPor, double valorAbertura, LocalDateTime fechadoEm,
                    String fechadoPor, double valorEsperado, Double valorContado, String observacao,
                    double vendasDinheiro, double reforcos, double retiradas, double devolucoes, List<Forma> formas,
                    List<Movimento> movimentos) {

    public enum Tipo { VENDA, CANCELAMENTO, DEVOLUCAO, REFORCO, RETIRADA }

    /** Negativa quando faltou dinheiro. Nula com o caixa aberto. */
    @JsonProperty
    public Double diferenca() {
        return valorContado == null ? null : Double.valueOf(Dinheiro.arredondar(valorContado - valorEsperado));
    }

    /** Vendas e devolucoes de uma forma de pagamento. Reforco e retirada ficam de fora. */
    public record Forma(String forma, double vendas, double devolucoes, double total) {
    }

    /** @param valor positivo quando entra e negativo quando sai */
    public record Movimento(long id, LocalDateTime data, Tipo tipo, String formaPagamento, double valor,
                            Integer vendaId, Integer devolucaoId, String funcionario, String motivo) {
    }

    /** Os caixas abertos no periodo. A diferenca soma so os que ja fecharam. */
    public record Relatorio(List<Caixa> caixas, Totais totais) {
    }

    public record Totais(double vendasDinheiro, double reforcos, double retiradas, double devolucoes,
                         double diferenca, List<Forma> formas) {
    }
}
