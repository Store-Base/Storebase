package com.storebase.util;

import tools.jackson.core.JsonParser;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.ValueDeserializer;

import java.math.BigDecimal;

public class LeitorQuantidade extends ValueDeserializer<BigDecimal> {

    @Override
    public BigDecimal deserialize(JsonParser leitor, DeserializationContext contexto) {
        if (!leitor.currentToken().isNumeric()) {
            return (BigDecimal) contexto.handleUnexpectedToken(contexto.constructType(BigDecimal.class), leitor);
        }
        return Quantidade.aceitar(leitor.getDecimalValue());
    }
}
