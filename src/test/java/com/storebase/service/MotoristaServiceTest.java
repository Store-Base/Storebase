package com.storebase.service;

import com.storebase.model.Motorista.Documento;
import com.storebase.model.Motorista.Entrada;
import com.storebase.model.Motorista.Prazo;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MotoristaServiceTest {
    private final LocalDate hoje = LocalDate.of(2026, 12, 28);

    @Test
    void classificaPrazoIncluindoHojeETrintaDias() {
        assertEquals(Prazo.VENCIDO, Prazo.em(hoje.minusDays(1), hoje));
        assertEquals(Prazo.A_VENCER, Prazo.em(hoje, hoje));
        assertEquals(Prazo.A_VENCER, Prazo.em(hoje.plusDays(30), hoje));
        assertEquals(Prazo.EM_DIA, Prazo.em(hoje.plusDays(31), hoje));
    }

    private Entrada entrada(String cpf, String cnh, String categoria, Documento... documentos) {
        return new Entrada(" Teste ", cpf, "(43) 99999-0000", cnh, categoria, hoje, true, true, null, List.of(documentos));
    }

    @Test
    void preservaZerosENormalizaCampos() {
        var e = MotoristaService.validar(entrada("529.982.247-25", "01234567890", " ae "));
        assertEquals("Teste", e.nome());
        assertEquals("52998224725", e.cpf());
        assertEquals("01234567890", e.cnh());
        assertEquals("43999990000", e.telefone());
        assertEquals("AE", e.categoria());
    }

    @Test
    void recusaCpfCnhECategoriaInvalidos() {
        assertThrows(IllegalArgumentException.class, () -> MotoristaService.validar(entrada("52998224724", "01234567890", "B")));
        assertThrows(IllegalArgumentException.class, () -> MotoristaService.validar(entrada(null, "01234567890", "B")));
        assertThrows(IllegalArgumentException.class, () -> MotoristaService.validar(entrada("52998224725", "ABC", "B")));
        assertThrows(IllegalArgumentException.class, () -> MotoristaService.validar(entrada("52998224725", "01234567890", "X")));
    }

    @Test
    void recusaDocumentosRepetidosOuSemValidade() {
        assertThrows(IllegalArgumentException.class, () -> MotoristaService.validar(entrada("52998224725", "01234567890",
                "D", new Documento("Curso", hoje), new Documento(" CURSO ", hoje.plusDays(1)))));
        assertThrows(IllegalArgumentException.class, () -> MotoristaService.validar(entrada("52998224725", "01234567890",
                "D", new Documento("cnh", hoje))));
        assertThrows(IllegalArgumentException.class, () -> MotoristaService.validar(entrada("52998224725", "01234567890",
                "D", new Documento("Curso", null))));
    }
}
