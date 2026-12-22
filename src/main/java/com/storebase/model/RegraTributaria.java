package com.storebase.model;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Linha da matriz tributaria: vale para um NCM e um destino, dentro da vigencia. Sem
 * codigoIbgeDestino, vale para a UF inteira. As aliquotas, as reducoes e a MVA sao percentuais.
 */
public record RegraTributaria(
        Long id,
        String ncm,
        String ufDestino,
        String codigoIbgeDestino,
        LocalDate vigenciaInicio,
        LocalDate vigenciaFim,
        String cstIbsCbs,
        // Sem o nome explicito, o Jackson pode tratar o "c" inicial de outro jeito.
        @JsonProperty("cClassTrib") String cClassTrib,
        BigDecimal aliqCbs,
        BigDecimal aliqIbsUf,
        BigDecimal aliqIbsMun,
        BigDecimal percReducao,
        BigDecimal aliqIs,
        BigDecimal valorIsUnitario,
        String cstIcms,
        BigDecimal aliqIcms,
        String cstIpi,
        BigDecimal aliqIpi,
        // Reducao da base do ICMS, e o que a substituicao tributaria usa quando a loja a cobra.
        BigDecimal percReducaoIcms,
        BigDecimal mvaSt,
        BigDecimal aliqIcmsSt) {
}
