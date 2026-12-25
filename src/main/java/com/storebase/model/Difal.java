package com.storebase.model;

import java.math.BigDecimal;
import java.time.LocalDate;

/** O diferencial de aliquota: as taxas que a loja mantem por UF e o que as notas destacaram. */
public final class Difal {

    private Difal() {
    }

    /** @param ncm vazio na regra geral da UF; senao, o comeco do NCM que tem taxa propria */
    public record Aliquota(String uf, String ncm, BigDecimal interna, BigDecimal fcp, String fonte,
                           LocalDate conferidoEm) {
    }

    /** O que recolher para uma UF no periodo, e o que voltou em devolucoes. */
    public record Resumo(String uf, int notas, BigDecimal difal, BigDecimal fcp, BigDecimal difalDevolvido,
                         BigDecimal fcpDevolvido) {
    }
}
