package com.storebase.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** Orcamentos que nao fecharam e o motivo de cada um. */
public final class VendaPerdida {

    private VendaPerdida() {}

    public record Motivo(int id, String nome, boolean ativo) {
    }

    /** @param observacao opcional */
    public record Pedido(Integer motivoId, String observacao) {
    }

    public record Orcamento(int id, LocalDateTime perdidoEm, String cliente, String vendedor, String motivo,
                            String observacao, BigDecimal valor) {
    }

    public record PorMotivo(String motivo, int quantidade, BigDecimal valor) {
    }

    /**
     * @param convertidos dos orcamentos feitos no periodo, os que viraram venda
     * @param abertos dos feitos no periodo, os que ainda nao viraram venda nem foram marcados
     */
    public record Relatorio(List<PorMotivo> motivos, List<Orcamento> orcamentos, int quantidade, BigDecimal valor,
                            int feitos, int convertidos, int perdidos, int abertos) {
    }
}
