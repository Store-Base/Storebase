package com.storebase.model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/** CT23: a regra de alerta por produto. */
class SituacaoEstoqueTest {

    @ParameterizedTest
    @CsvSource({
            // minimo padrao: igual a regra antiga, com cortes em 5 e 10
            "4, 10, CRITICO", "5, 10, BAIXO", "7, 10, BAIXO", "9, 10, BAIXO", "10, 10, OK",
            "24, 50, CRITICO", "30, 50, BAIXO", "50, 50, OK",
            // metade de um minimo impar
            "2, 5, CRITICO", "3, 5, BAIXO",
            "0, 0, OK", "0, 1, CRITICO"
    })
    void situacaoSegueOMinimoDoProduto(int quantidade, int minimo, SituacaoEstoque esperada) {
        assertEquals(esperada, SituacaoEstoque.de(java.math.BigDecimal.valueOf(quantidade), java.math.BigDecimal.valueOf(minimo)));
    }

    @Test
    void semMinimoCarregadoNaoInventaSituacao() {
        assertNull(new Produto().getSituacaoEstoque());
    }
}
