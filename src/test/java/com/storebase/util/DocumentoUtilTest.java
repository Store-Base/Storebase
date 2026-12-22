package com.storebase.util;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DocumentoUtilTest {

    // 12.ABC.345/01DE-35 e o exemplo do material do Serpro sobre o CNPJ alfanumerico.
    @ParameterizedTest
    @ValueSource(strings = {"529.982.247-25", "52998224725", "11.222.333/0001-81", "11222333000181",
            "12.ABC.345/01DE-35", "12abc34501de35"})
    void aceitaDocumentoValidoComOuSemMascara(String documento) {
        assertTrue(DocumentoUtil.valido(documento));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "123", "529.982.247-26", "111.111.111-11", "5299822472A",
            "11.222.333/0001-82", "00.000.000/0000-00", "12.ABC.345/01DE-36", "12ABC34501DE3A"})
    void recusaDocumentoInvalido(String documento) {
        assertFalse(DocumentoUtil.valido(documento));
    }

    @Test
    void tipoSaiDaQuantidadeDeCaracteres() {
        assertEquals(DocumentoUtil.Tipo.CPF, DocumentoUtil.tipo("529.982.247-25"));
        assertEquals(DocumentoUtil.Tipo.CNPJ, DocumentoUtil.tipo("12.ABC.345/01DE-35"));
        assertNull(DocumentoUtil.tipo("123"));
    }
}
